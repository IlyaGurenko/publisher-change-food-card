package ru.itone.illya4gurenko.publisher_change_food_card.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import ru.itone.illya4gurenko.publisher_change_food_card.dao.PomDao;
import ru.itone.illya4gurenko.publisher_change_food_card.exception.FileProcessingException;
import ru.itone.illya4gurenko.publisher_change_food_card.metrics.PublisherMetrics;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Сервис периодического сканирования входного каталога на наличие новых файлов.
 */
@Slf4j
@Service
@EnableScheduling
@RequiredArgsConstructor
public class CheckDirService {

    private final ProcessFileService processFileService;
    private final PomDao pomDao;

    @Value("${spring.files.dir}")
    private String dir;

    /**
     * Сканирует входную директорию, отфильтровывает каталоги, скрытые и уже обработанные файлы.
     * Найденные новые файлы передаёт в сервис обработки ProcessFileService.
     */
    @Scheduled(fixedDelayString = "${spring.files.scan-interval:5000}")
    public void scan() {
        Path dirPath = Paths.get(dir);

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dirPath)) {
            for (Path filePath : stream) {
                if (Files.isDirectory(filePath)) {
                    continue;
                }
                String fileName = filePath.getFileName().toString();
                if (fileName.startsWith(".") || Files.isHidden(filePath)) {
                    continue;
                }

                if (pomDao.existsByFilename(fileName)) {
                    continue;
                }
                log.info("Detected new file in input directory: filename={}", fileName);

                try {
                    processFileService.process(filePath, PublisherMetrics.CHANNEL_SCAN);
                } catch (Exception e) {
                    log.warn("File processing completed with error: filename={}, reason={}", fileName, e.getMessage());
                }
            }
        } catch (IOException e) {
            log.error("Failed to scan input directory: dir={}", dir, e);
            throw new FileProcessingException("error check dir", e);
        }
    }
}
