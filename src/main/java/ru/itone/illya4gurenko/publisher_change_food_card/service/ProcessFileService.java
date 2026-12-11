package ru.itone.illya4gurenko.publisher_change_food_card.service;

import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.itone.illya4gurenko.publisher_change_food_card.config.ConstantsUtils;
import ru.itone.illya4gurenko.publisher_change_food_card.dao.GruDao;
import ru.itone.illya4gurenko.publisher_change_food_card.dao.PomDao;
import ru.itone.illya4gurenko.publisher_change_food_card.exception.FileProcessingException;
import ru.itone.illya4gurenko.publisher_change_food_card.exception.FileValidationException;
import ru.itone.illya4gurenko.publisher_change_food_card.metrics.PublisherMetrics;
import ru.itone.illya4gurenko.publisher_change_food_card.oracle.repository.GruVistaTabRepository;
import ru.itone.illya4gurenko.publisher_change_food_card.postgres.entity.FileStatus;
import ru.itone.illya4gurenko.publisher_change_food_card.service.visitor.EnrollVisitor;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessFileService {

    private final PomDao pomDao;
    private final GruDao gruDao;
    private final GruVistaTabRepository gruVistaTabRepository;
    private final GenerateDirService generateDirService;
    private final PublisherMetrics publisherMetrics;

    /**
     * Обрабатывает файл и учитывает канал поступления.
     *
     * @param path    путь к файлу
     * @param channel {@code grpc}, {@code multipart}, {@code chunked} или {@code scan}
     */
    public void process(Path path, String channel) throws IOException {
        Timer.Sample sample = publisherMetrics.startFileProcessing();
        String result = "error";

        try {
            processInternal(path);
            result = "success";
        } finally {
            publisherMetrics.finishFileProcessing(sample, channel, result);
        }
    }

    /**
     * Главный координирующий метод жизненного цикла обработки файла:
     * 1 Проверяет отсутствие дубликата в БД POM.
     * 2 Переносит файл в in_progress, если он поступил из каталога.
     * 3 Предварительно вычитывает последнюю строку через RandomAccessFile.
     * 4 Запускает построчную обработку реестра через паттерн EnrollVisitor.
     * 5 Обновляет финальные статусы в БД и перемещает файл в success или error.
     *
     * @param path путь к обрабатываемому файлу.
     * @throws FileProcessingException при фатальных технических сбоях или повторной обработке.
     * @throws FileValidationException при обнаружении ошибок в структуре файла.
     */
    private void processInternal(Path path) throws IOException {
        String filename = path.getFileName().toString().replace(ConstantsUtils.POINT_IN_PROGRESS, "");
        if (pomDao.existsByFilename(filename)) {
            log.warn("file exist in db: {}", filename);
            throw new FileProcessingException("file already exist");
        }
        Path inProgressPath = null;
        EnrollVisitor visitor = null;

        try{
            log.info("start process file: {}", filename);
            //если он с контроллеров
            if (path.getFileName().toString().endsWith(ConstantsUtils.POINT_IN_PROGRESS)) {
                inProgressPath = path;
            } else {
                inProgressPath = generateDirService.moveToInProgress(path);
            }
            String fullPathDir = inProgressPath.getParent().toAbsolutePath().toString();
            String lastLine = readLastLine(inProgressPath);
            if (lastLine == null || lastLine.isBlank()) {
                log.warn("error empty last line in: {}", filename);
                throw new FileProcessingException("file or trailer empty");
            }
            visitor = new EnrollVisitor(pomDao, gruDao,lastLine, fullPathDir, filename);
            try (Stream<String> lines = Files.lines(inProgressPath, StandardCharsets.UTF_8)) {
                lines.forEach(visitor::visit);
            }
            pomDao.updateFileStatus(visitor.getFileEntity(), FileStatus.SUCCESS, null);
            generateDirService.moveToSuccess(inProgressPath, filename);
            log.info("file: {} move in success", filename);
        } catch (FileValidationException e) {
            log.warn("Validation failed for file {}: {}", filename, e.getMessage());
            if (visitor != null && visitor.getFileEntity() != null) {
                Long fileId = visitor.getFileEntity().getId();
                String errorMsg = "technical error: " + e.getMessage();
                if (errorMsg.length() > 100) {
                    errorMsg = errorMsg.substring(0, 100);
                }
                pomDao.updateFileStatus(visitor.getFileEntity(), FileStatus.ERROR, errorMsg);                gruVistaTabRepository.deleteByFileId(fileId);
            }
            moveToErrorQuietly(inProgressPath, filename);
            throw e;

        } catch (Exception e) {
            log.error("technical error processing file {}: {}", filename, e.getMessage(), e);
            if (visitor != null && visitor.getFileEntity() != null) {
                Long fileId = visitor.getFileEntity().getId();
                String errorMsg = "technical error: " + e.getMessage();
                if (errorMsg.length() > 100) {
                    errorMsg = errorMsg.substring(0, 100);
                }
                pomDao.updateFileStatus(visitor.getFileEntity(), FileStatus.ERROR, errorMsg);
                gruVistaTabRepository.deleteByFileId(fileId);
            }
            moveToErrorQuietly(inProgressPath, filename);
            throw e;
        }
    }
    /**
     * Безопасно перемещает файл в каталог error, подавляя исключения,
     * чтобы не маскировать первоначальную ошибку обработки.
     *
     * @param inProgressPath путь к файлу в рабочей папке.
     * @param filename       имя файла.
     */
    private void moveToErrorQuietly(Path inProgressPath, String filename) {
        if (inProgressPath != null && Files.exists(inProgressPath)) {
            try {
                generateDirService.moveToError(inProgressPath, filename);
            } catch (IOException e) {
                log.error("failed to move file to error dir: {}", filename, e);
            }
        }
    }

    private String readLastLine(Path path) throws IOException {
        try (RandomAccessFile fileHandler = new RandomAccessFile(path.toFile(), "r")) {
            long fileLength = fileHandler.length() - 1;
            if (fileLength < 0) {
                return null;
            }

            StringBuilder sb = new StringBuilder();
            for (long filePointer = fileLength; filePointer != -1; filePointer--) {
                fileHandler.seek(filePointer);
                int readByte = fileHandler.readByte();

                if (readByte == 0xA) { // символ \n
                    if (filePointer == fileLength) {
                        continue; // пропускаем завершающий перенос строки
                    }
                    break;
                } else if (readByte == 0xD) { // символ \r
                    if (filePointer == fileLength - 1) {
                        continue;
                    }
                    break;
                }
                sb.append((char) readByte);
            }
            return sb.reverse().toString();
        }
    }
}
