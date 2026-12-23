package ru.itone.illya4gurenko.publisher_change_food_card.dao;

/**
 * Запись с кодом и текстовым описанием ошибки валидации строки файла.
 */
public record ValidationError(
        String code,
        String message
) {}
