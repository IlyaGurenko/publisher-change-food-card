package ru.itone.illya4gurenko.publisher_change_food_card.exception;

/**
 * Исключение, сигнализирующее о нарушении формата или правил валидации входного файла.
 */
public class FileValidationException extends RuntimeException {

    /**
     * Создаёт исключение валидации с указанным сообщением об ошибке.
     */
    public FileValidationException(String message) {
        super(message);
    }
}
