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

/**
 * Сервис полного жизненного цикла потоковой валидации, сохранения и маршрутизации файлов.
 */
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
     * Запускает обработку файла с фиксацией метрик по каналу поступления и длительности выполнения.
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
     * Выполняет проверку дубликатов, построчный разбор через EnrollVisitor, обновление статусов в БД и перенос файла.
     * При ошибке валидации или техническом сбое откатывает записи Oracle и перемещает файл в каталог error.
     */
    private void processInternal(Path path) throws IOException {
        String filename = path.getFileName().toString().replace(ConstantsUtils.POINT_IN_PROGRESS, "");
        if (pomDao.existsByFilename(filename)) {
            log.warn("File already exists in database: filename={}", filename);
            throw new FileProcessingException("file already exist");
        }
        Path inProgressPath = null;
        EnrollVisitor visitor = null;

        try {
            log.info("Started processing file: filename={}", filename);
            if (path.getFileName().toString().endsWith(ConstantsUtils.POINT_IN_PROGRESS)) {
                inProgressPath = path;
            } else {
                inProgressPath = generateDirService.moveToInProgress(path);
            }
            String fullPathDir = inProgressPath.getParent().toAbsolutePath().toString();
            String lastLine = readLastLine(inProgressPath);
            if (lastLine == null || lastLine.isBlank()) {
                log.warn("File or trailer line is empty: filename={}", filename);
                throw new FileProcessingException("file or trailer empty");
            }
            visitor = new EnrollVisitor(pomDao, gruDao, lastLine, fullPathDir, filename);
            try (Stream<String> lines = Files.lines(inProgressPath, StandardCharsets.UTF_8)) {
                lines.forEach(visitor::visit);
            }
            pomDao.updateFileStatus(visitor.getFileEntity(), FileStatus.SUCCESS, null);
            generateDirService.moveToSuccess(inProgressPath, filename);
            log.info("File processed successfully: filename={}", filename);
        } catch (FileValidationException e) {
            log.warn("File validation failed: filename={}, reason={}", filename, e.getMessage());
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

        } catch (Exception e) {
            log.error("Technical error while processing file: filename={}", filename, e);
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
     * Перемещает файл в каталог error, подавляя ошибки ввода-вывода, чтобы не скрыть исходное исключение.
     */
    private void moveToErrorQuietly(Path inProgressPath, String filename) {
        if (inProgressPath != null && Files.exists(inProgressPath)) {
            try {
                generateDirService.moveToError(inProgressPath, filename);
            } catch (IOException e) {
                log.error("Failed to move file to error directory: filename={}", filename, e);
            }
        }
    }

    /**
     * Считывает последнюю непустую строку файла с конца с использованием RandomAccessFile.
     */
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

                if (readByte == 0xA) {
                    if (filePointer == fileLength) {
                        continue;
                    }
                    break;
                } else if (readByte == 0xD) {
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
