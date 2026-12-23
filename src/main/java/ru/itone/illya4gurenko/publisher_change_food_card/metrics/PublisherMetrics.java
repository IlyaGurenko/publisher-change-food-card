package ru.itone.illya4gurenko.publisher_change_food_card.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Централизованный компонент бизнес-метрик сервиса app-publisher.
 * Объединяет имена метрик и теги для учёта обработанных файлов и записей.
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
     * Запускает замер времени обработки файла.
     */
    public Timer.Sample startFileProcessing() {
        return Timer.start(meterRegistry);
    }

    /**
     * Фиксирует итоговый счётчик и длительность обработки файла по каналу и результату.
     */
    public void finishFileProcessing(Timer.Sample sample, String channel, String result) {
        meterRegistry.counter(FILES_METRIC, "channel", channel, "result", result).increment();
        sample.stop(meterRegistry.timer(PROCESSING_METRIC, "result", result));
    }

    /**
     * Увеличивает счётчик записей, сохранённых в целевую базу данных.
     */
    public void countRecord(String target, String result) {
        meterRegistry.counter(RECORDS_METRIC, "target", target, "result", result).increment();
    }
}
