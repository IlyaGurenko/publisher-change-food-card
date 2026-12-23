# app-publisher

Сервис приёма, потоковой валидации и сохранения банковских реестров в `itone-pipeline`. Записывает аудит файлов и ошибок валидации в PostgreSQL (схема `pom`) и загружает валидные проводки в Oracle (`GRU.GRU_VISTA_TAB` со статусом `WAIT`) для последующей обработки в `app-adapter`.

## Стек

- **Язык:** Java 21 (Gradle Java Toolchain `21`)
- **Фреймворк:** Spring Boot `3.3.5` (Spring Web, Spring Data JPA, Spring Validation, Spring Boot Actuator)
- **Сборка:** Gradle `9.5.1`, `bootJar` (`build/libs/app-publisher-0.0.1-SNAPSHOT.jar`)
- **RPC и сериализация:** gRPC `1.60.0` (`net.devh:grpc-server-spring-boot-starter:3.1.0.RELEASE`), Protobuf `3.25.1` (`file_upload.proto`)
- **Базы данных и миграции:** Dual DataSource — Oracle (`ojdbc11`, `@Primary`, схема `GRU`) и PostgreSQL (`postgresql`, схема `pom`); Liquibase (`LiquibaseConfiguration` с двумя независимыми `SpringLiquibase`-бинами)
- **Наблюдаемость:** SLF4J + Logback (`file-logback.xml`), Micrometer + Prometheus (`/actuator/prometheus`), Micrometer Tracing OpenTelemetry bridge + OTLP HTTP exporter (`4318/v1/traces`)
- **Тестирование:** Spring Boot Test, JUnit 5 (`5.10.0`), Mockito (`5.11.0`), Testcontainers `1.19.7` (`postgresql`, `oracle-xe`), JaCoCo

## Архитектура и логика работы

Сервис принимает файлы по четырём каналам и прогоняет их через единый конвейер потоковой обработки `ProcessFileService`:

```text
HTTP Multipart (/api/files/upload, 8081) --+
HTTP Raw Stream (/api/files/stream, 8081) -+
gRPC uploadFile (9090) --------------------+--> ProcessFileService --> EnrollVisitor (построчно)
CheckDirService (сканер spring.files.dir) -+                              |
                                                           +--------------+--------------+
                                                           v                             v
                                                    PostgreSQL (pom)               Oracle (GRU)
                                                    pom.file                       GRU.GRU_VISTA_TAB
                                                    pom.unit                       (FOC_STATUS = 'WAIT')
                                                    pom.unit_error
```

Основные компоненты и жизненный цикл файла:

- **Входные каналы:**
  - `FileMultipartController` (`POST /api/files/upload`) и `FileChunkedController` (`POST /api/files/stream`) проверяют уникальность имени в `pom.file` и сохраняют поток в `<data>/<yyyyMMdd>/in_progress/<filename>.in_progress` через `GenerateDirService`.
  - `FileUploadGrpcService` принимает поток чанков `FileChunk` и по `onCompleted` передаёт собранный файл в `ProcessFileService`.
  - `CheckDirService` по расписанию (`spring.files.scan-interval`, по умолчанию `5000` мс) сканирует каталог `spring.files.dir`, пропуская каталоги, скрытые и уже зарегистрированные в `pom.file` файлы.
- **Валидация и сохранение (`ProcessFileService`, `EnrollVisitor`):**
  - Последняя строка файла считывается заранее через `RandomAccessFile`, затем файл читается потоково в `UTF-8` (`Files.lines`).
  - Проверяется имя файла по шаблону `^Z(\d{3})(\d{3})\.[A-Za-z0-9_]+_ENROLL\d+\.(\d{3})$`, заголовок (`H <yyyyMMdd> <HHmmss> IMMEDIATE` или `INTIME <yyyyMMdd> <HHmmss>`), строки тела фиксированной длины 152 символа (`fullName` `[0..100]`, `account` `[100..130]`, `operationType` `[130..132]` из `CR`/`DR`/`ZR`, `amount` `[132..152] >= 0`) и трейлер (`T <count>`) со сверкой числа строк.
  - Валидные строки записываются в `pom.unit` (`SUCCESS`) и `GRU.GRU_VISTA_TAB` (`GruDao`: `FOC_STATUS = 'WAIT'`, `FOC_TYPE = IMMEDIATE|INTIME`, `FOC_TS = null` для `IMMEDIATE`).
  - При успешной обработке статус `pom.file` переводится в `SUCCESS`, файл переносится в `<data>/<yyyyMMdd>/success/<filename>.success`.
  - При ошибке валидации или техническом сбое статус `pom.file` переводится в `ERROR`, все строки файла в `GRU.GRU_VISTA_TAB` откатываются (`deleteByFileId`), ошибки фиксируются в `pom.unit_error`, файл переносится в `<data>/<yyyyMMdd>/error/<filename>.error`.
- **Очистка каталогов (`DataCleanupService`):** при старте (`ApplicationReadyEvent`) и по `spring.files.cleanup-cron` (`0 0 1 * * ?`) удаляет суточные директории формата `yyyyMMdd` старше `spring.files.retention-days` (3 дня).

Схемы и миграции Liquibase (`LiquibaseConfiguration`, автоконфигурация `spring.liquibase.enabled: false`):

- **PostgreSQL** (`db/changelog/postgres/db.changelog-master.yaml`, служебные таблицы `databasechangelog_publisher` / `databasechangeloglock_publisher`): схема `pom`, таблицы `pom.file`, `pom.unit`, `pom.unit_error`.
- **Oracle** (`db/changelog/oracle/db.changelog-master.yaml`): `GRU.GRU_VISTA_TAB` (`GRU_VISTA_SEQ`), `GRU.GRU_REJECT_TAB` (`GRU_REJECT_SEQ`), индексы и гранты для пользователя `ACC_APP_ADAPTER`.

Прикладные метрики (`PublisherMetrics`): `itone_publisher_files_total{channel,result}`, `itone_publisher_records_total{target,result}`, `itone_publisher_file_processing_seconds{result}`.

## API и эндпоинты

### Прикладные эндпоинты

- **HTTP (порт `8081`, в `itone-pipeline` проброшен как `8082:8081`):**
  - `POST /api/files/upload` (`Content-Type: multipart/form-data`, поле `file`) — приём файла; возвращает `200 OK` или `400 Bad Request` (пустой файл/имя или дубликат в `pom.file`).
  - `POST /api/files/stream` — приём сырого потока байтов в теле запроса; обязательный заголовок `X-File-Name`. Возвращает `200 OK` или `400 Bad Request`.
- **gRPC (порт `9090`, `grpc.server.port`):**
  - `ru.itone.illya4gurenko.grpc.FileUploadService/uploadFile` (`file_upload.proto`) — client-streaming `FileChunk{file_name, content}` -> `UploadStatus{is_success, message, bytes_received}`.

### Actuator и метрики (порт `8081`)

В `management.endpoints.web.exposure.include` открыты `health,info,metrics,prometheus`:

- `GET /actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness` (`show-details: never`, probes включены);
- `GET /actuator/prometheus`, `/actuator/metrics`, `/actuator/info`.

Аутентификация на HTTP и gRPC эндпоинтах не используется (сервис рассчитан на работу внутри закрытой сети контура).

## Конфигурация

Локальная конфигурация хранится в `src/main/resources/application.yaml`.

Ключевые параметры и переменные окружения:

| Параметр / переменная | По умолчанию | Назначение |
|---|---|---|
| `server.port` | `8081` | HTTP-порт приложения и Actuator |
| `grpc.server.port` | `9090` | Порт gRPC-сервера |
| `ORACLE_HOST`, `ORACLE_PORT`, `ORACLE_USERNAME`, `ORACLE_PASSWORD` | `localhost`, `1521`, `gru`, `root` | Подключение `spring.datasource.oracle` (сервис `XE`) |
| `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_USERNAME`, `POSTGRES_PASSWORD` | `localhost`, `5432`, `itone_user`, `root` | Подключение `spring.datasource.postgres` (БД `itone_db`) |
| `SPRING_FILES_DIR` (`spring.files.dir`) | `./input_files` | Входной каталог для `CheckDirService` |
| `SPRING_FILES_DATA` (`spring.files.data`) | `./data` | Рабочий каталог суточных папок `in_progress`/`success`/`error` |
| `SPRING_FILES_SCAN_INTERVAL` (`spring.files.scan-interval`) | `5000` | Интервал сканирования входного каталога, мс |
| `spring.files.retention-days` | `3` | Срок хранения суточных каталогов в днях |
| `spring.files.cleanup-cron` | `"0 0 1 * * ?"` | Расписание очистки каталогов |
| `TRACING_ENABLED`, `TRACING_SAMPLING_PROBABILITY` | `true`, `1.0` | Настройка OpenTelemetry-трейсинга |
| `OTEL_EXPORTER_OTLP_TRACES_ENDPOINT` | `http://localhost:4318/v1/traces` | OTLP HTTP-эндпоинт для отправки спанов |

Интеграция с `sys-config-server` реализована в `ConfigServerEnvironmentPostProcessor` (подключён через `META-INF/spring.factories`). Приоритет: переменные окружения ОС (`systemEnvironment`) > `sys-config-server` > локальные файлы конфигурации.

| Переменная | По умолчанию | Назначение |
|---|---|---|
| `SYS_CONFIG_ENABLED` | `false` | Включение загрузки из `sys-config-server` |
| `SYS_CONFIG_SERVER_URL` | `http://sys-config-server:8080` | Базовый URL конфиг-сервера |
| `SYS_CONFIG_APPLICATION` | `app-publisher` | Имя приложения |
| `SYS_CONFIG_PROFILE` | `docker` | Профиль конфигурации |
| `SYS_CONFIG_RETRIES` | `10` | Количество попыток при старте |
| `SYS_CONFIG_RETRY_DELAY_MS` | `3000` | Пауза между попытками, мс |
| `SYS_CONFIG_FAIL_FAST` | `true` | Прерывать запуск при недоступности конфиг-сервера |

Логирование (`src/main/resources/file-logback.xml`): каталог задаётся свойством `app-publisher.dynamic.log.path` (`./logs`), вывод в консоль и ротируемый файл `app.log` (25 MB, 3 дня, лимит 1 GB). Формат:

```text
%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n
```

## Локальный запуск

Требуется **JDK 21** и Docker (для локальных контейнеров PostgreSQL и Oracle XE).

1. Поднять локальные БД из `docker-compose.yml` репозитория:

```bash
docker compose up -d postgres oracle
docker compose ps
```

Дождаться перехода обоих контейнеров в статус `healthy` (Oracle стартует 30–60 секунд). Миграция `003-gru-indexes-grants.sql` выдаёт права пользователю `ACC_APP_ADAPTER`; при автономном запуске без init-скрипта `itone-pipeline` создайте этого пользователя в Oracle заранее, если его ещё нет.

2. Создать входной каталог, если он отсутствует:

```bash
mkdir -p input_files
```

3. Запуск через Gradle:

```bash
./gradlew bootRun
```

Windows PowerShell:

```powershell
.\gradlew.bat bootRun
```

4. Альтернатива — сборка и запуск `bootJar`:

```bash
./gradlew clean bootJar -x test
java -jar build/libs/app-publisher-0.0.1-SNAPSHOT.jar
```

Или запуск вместе с приложением в Docker:

```bash
docker compose up -d --build
```

5. Проверка health и метрик:

```bash
curl http://localhost:8081/actuator/health
curl http://localhost:8081/actuator/prometheus
```

## Тестирование

Требуется **JDK 21**.

Unit-тесты (`src/test/java`, автоматически формируется отчёт JaCoCo в `build/reports/jacoco`):

```bash
./gradlew test
```

Windows PowerShell:

```powershell
.\gradlew.bat test
```

Интеграционные тесты (`src/integrationTest/java`: `ContextLoadsTest`, `MultipartTest`, `ChunkedTest`, `GrpcTest`, `SystemDirTest`) используют Testcontainers (`postgres:16-alpine` и `gvenzl/oracle-xe:11-slim`) и требуют запущенного Docker:

```bash
./gradlew integrationTest
```

Windows PowerShell:

```powershell
.\gradlew.bat integrationTest
```
