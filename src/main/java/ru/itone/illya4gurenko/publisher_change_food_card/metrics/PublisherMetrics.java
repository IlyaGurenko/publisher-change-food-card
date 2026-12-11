package ru.itone.illya4gurenko.publisher_change_food_card.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Централизованные бизнес-метрики publisher.
 * <p>
 * Имена и теги собраны в одном месте, чтобы контроллеры, gRPC-сервис, сканер каталога
 * и DAO не дублировали строковые константы.
 * </p>
 */
@Component
@RequiredArgsConstructor
public class PublisherMetrics {

    public static final String CHANNEL_GRPC = "grpc";
    public static final String CHANNEL_MULTIPART = "multipart";
    public static final String CHANNEL_CHUNKED = "chunked";
    public static final String CHANNEL_SCAN = "scan";

    public static final String TARGET_POSTGRES = "postgres";
    public static final String TARGET_ORACLE = "oracle";

    private static final String FILES_METRIC = "itone_publisher_files_total";
    private static final String RECORDS_METRIC = "itone_publisher_records_total";
    private static final String PROCESSING_METRIC = "itone_publisher_file_processing_seconds";

    private final MeterRegistry meterRegistry;

    /**
     * Стартует замер обработки файла.
     */
    public Timer.Sample startFileProcessing() {
        return Timer.start(meterRegistry);
    }

    /**
     * Фиксирует итог обработки файла: счётчик по каналу и длительность.
     *
     * @param sample  замер, полученный из {@link #startFileProcessing()}
     * @param channel {@code grpc}, {@code multipart}, {@code chunked}, {@code scan}
     * @param result  {@code success} или {@code error}
     */
    public void finishFileProcessing(Timer.Sample sample, String channel, String result) {
        meterRegistry.counter(FILES_METRIC, "channel", channel, "result", result).increment();
        sample.stop(meterRegistry.timer(PROCESSING_METRIC, "result", result));
    }

    /**
     * Учитывает запись, сохранённую в целевую БД.
     *
     * @param target {@code postgres} или {@code oracle}
     * @param result {@code success} или {@code error}
     */
    public void countRecord(String target, String result) {
        meterRegistry.counter(RECORDS_METRIC, "target", target, "result", result).increment();
    }
}
