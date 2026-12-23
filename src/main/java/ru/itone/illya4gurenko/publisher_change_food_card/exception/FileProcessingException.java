package ru.itone.illya4gurenko.publisher_change_food_card.exception;

/**
 * Исключение, сигнализирующее о технической ошибке в процессе обработки файла.
 */
public class FileProcessingException extends RuntimeException {

    /**
     * Создаёт исключение с описанием причины ошибки обработки файла.
     */
    public FileProcessingException(String message) {
        super(message);
    }

    /**
     * Создаёт исключение с описанием причины ошибки и исходным исключением.
     */
    public FileProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
