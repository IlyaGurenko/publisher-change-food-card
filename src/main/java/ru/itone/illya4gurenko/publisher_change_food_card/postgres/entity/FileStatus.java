package ru.itone.illya4gurenko.publisher_change_food_card.postgres.entity;

/**
 * Перечисление статусов обработки файла и его отдельных строк в БД POM.
 */
public enum FileStatus {
    /** Успешное завершение обработки. */
    SUCCESS,
    /** Обработка выполняется. */
    IN_PROCESS,
    /** Обработка завершилась с ошибкой. */
    ERROR
}
