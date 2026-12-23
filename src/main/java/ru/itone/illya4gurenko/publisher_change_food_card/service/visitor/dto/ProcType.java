package ru.itone.illya4gurenko.publisher_change_food_card.service.visitor.dto;

/**
 * Перечисление режимов обработки данных файла.
 */
public enum ProcType {
    /** Немедленная обработка при поступлении. */
    IMMEDIATE,

    /** Отложенная обработка к указанной дате и времени. */
    INTIME
}
