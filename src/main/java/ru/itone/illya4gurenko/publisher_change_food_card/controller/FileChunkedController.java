package ru.itone.illya4gurenko.publisher_change_food_card.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.itone.illya4gurenko.publisher_change_food_card.dao.PomDao;
import ru.itone.illya4gurenko.publisher_change_food_card.metrics.PublisherMetrics;
import ru.itone.illya4gurenko.publisher_change_food_card.service.GenerateDirService;
import ru.itone.illya4gurenko.publisher_change_food_card.service.ProcessFileService;

import java.io.IOException;
import java.nio.file.Path;

/**
 * REST-контроллер для приёма файлов в виде прямого HTTP-потока байтов.
 */
@Slf4j
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileChunkedController {

    private final ProcessFileService processFileService;
    private final GenerateDirService generateDirService;
    private final PomDao pomDao;

    /**
     * Принимает файл через прямой потоковый HTTP POST-запрос, проверяет заголовки и отсутствие дубликата в БД.
     * Сохраняет поток во временный каталог in_progress и передаёт файл в сервис обработки.
     */
    @PostMapping(value = "/stream")
    public ResponseEntity<String> uploadChunkedStream(
            @RequestHeader(value = "X-File-Name", required = false) String headerFilename,
            @RequestHeader(value = "filename", required = false) String altFilename,
            HttpServletRequest request) throws IOException {

        String filename = headerFilename != null ? headerFilename : altFilename;
        if (pomDao.existsByFilename(filename)) {
            log.warn("File already exists in database: filename={}", filename);
            return ResponseEntity.badRequest().body("File " + filename + " already processed");
        }
        if (filename == null || filename.isBlank()) {
            log.warn("Received chunked stream upload with empty filename, generating fallback name");
            filename = "received_stream_file_" + System.currentTimeMillis();
        }
        if (headerFilename == null || headerFilename.isBlank()) {
            log.warn("Missing required header X-File-Name in chunked stream upload");
            return ResponseEntity.badRequest().body("Header 'X-File-Name' is required");
        }

        Path inProgressPath = generateDirService.readStreamInprogress(request.getInputStream(), filename);
        processFileService.process(inProgressPath, PublisherMetrics.CHANNEL_CHUNKED);
        log.info("Chunked stream file processed successfully: filename={}", filename);
        return ResponseEntity.ok("Stream file processed successfully: " + filename);
    }
}
