package ru.itone.illya4gurenko.publisher_change_food_card.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ru.itone.illya4gurenko.publisher_change_food_card.config.ConstantsUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Сервис управления суточной структурой каталогов и перемещения файлов между этапами обработки.
 */
@Slf4j
@Service
public class GenerateDirService {

    @Value("${spring.files.data:./data}")
    private String dir;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    /**
     * Формирует суточную структуру каталогов с поддиректориями in_progress, success и error.
     */
    public Path createDir() throws IOException {
        String today = LocalDate.now().format(DATE_FORMAT);
        Path newDir = Paths.get(dir, today);
        Files.createDirectories(newDir.resolve(ConstantsUtils.DIR_IN_PROGRESS));
        Files.createDirectories(newDir.resolve(ConstantsUtils.DIR_SUCCESS));
        Files.createDirectories(newDir.resolve(ConstantsUtils.DIR_ERROR));
        log.debug("Ensured daily processing directories exist: path={}", newDir);
        return newDir;
    }

    /**
     * Перемещает входной файл в каталог in_progress с добавлением суффикса .in_progress.
     */
    public Path moveToInProgress(Path path) throws IOException {
        Path todayDir = createDir();
        String originalName = path.getFileName().toString();
        Path targetPath = todayDir.resolve(ConstantsUtils.DIR_IN_PROGRESS).resolve(originalName + ConstantsUtils.POINT_IN_PROGRESS);

        Files.move(path, targetPath, StandardCopyOption.REPLACE_EXISTING);
        log.info("Moved file to in_progress directory: filename={}, target={}", originalName, targetPath);
        return targetPath;
    }

    /**
     * Перемещает успешно обработанный файл в каталог success с добавлением суффикса .success.
     */
    public Path moveToSuccess(Path inProgressPath, String fileName) throws IOException {
        Path todayDir = createDir();
        Path successPath = todayDir.resolve(ConstantsUtils.DIR_SUCCESS).resolve(fileName + ConstantsUtils.POINT_SUCCESS);
        Files.move(inProgressPath, successPath, StandardCopyOption.REPLACE_EXISTING);
        log.info("Moved file to success directory: filename={}, target={}", fileName, successPath);
        return successPath;
    }

    /**
     * Перемещает файл с ошибками в каталог error с добавлением суффикса .error.
     */
    public Path moveToError(Path inProgressPath, String fileName) throws IOException {
        Path todayDir = createDir();
        Path errorPath = todayDir.resolve(ConstantsUtils.DIR_ERROR).resolve(fileName + ConstantsUtils.POINT_ERROR);
        Files.move(inProgressPath, errorPath, StandardCopyOption.REPLACE_EXISTING);
        log.info("Moved file to error directory: filename={}, target={}", fileName, errorPath);
        return errorPath;
    }

    /**
     * Сохраняет входной поток байтов из контроллера в каталог in_progress.
     */
    public Path readStreamInprogress(InputStream inputStream, String fileName) throws IOException {
        Path todayDir = createDir();
        Path targetPath = todayDir.resolve(ConstantsUtils.DIR_IN_PROGRESS).resolve(fileName + ConstantsUtils.POINT_IN_PROGRESS);
        Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
        log.info("Saved incoming stream to in_progress directory: filename={}, target={}", fileName, targetPath);
        return targetPath;
    }
}
