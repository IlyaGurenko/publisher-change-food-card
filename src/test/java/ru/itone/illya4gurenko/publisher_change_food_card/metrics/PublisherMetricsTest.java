package ru.itone.illya4gurenko.publisher_change_food_card.metrics;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Тесты метрик PublisherMetrics")
class PublisherMetricsTest {

    @Test
    @DisplayName("Подсчёт обработанных файлов, записей и времени обработки")
    void shouldCountFilesRecordsAndDuration() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        PublisherMetrics metrics = new PublisherMetrics(registry);

        Timer.Sample sample = metrics.startFileProcessing();
        metrics.finishFileProcessing(sample, PublisherMetrics.CHANNEL_GRPC, "success");
        metrics.countRecord(PublisherMetrics.TARGET_POSTGRES, "success");
        metrics.countRecord(PublisherMetrics.TARGET_ORACLE, "error");

        assertEquals(1.0, registry.get("itone_publisher_files_total")
                .tag("channel", "grpc").tag("result", "success").counter().count());
        assertEquals(1L, registry.get("itone_publisher_file_processing_seconds")
                .tag("result", "success").timer().count());
        assertEquals(1.0, registry.get("itone_publisher_records_total")
                .tag("target", "postgres").tag("result", "success").counter().count());
        assertEquals(1.0, registry.get("itone_publisher_records_total")
                .tag("target", "oracle").tag("result", "error").counter().count());
    }
}
