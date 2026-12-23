package ru.itone.illya4gurenko.publisher_change_food_card.service.visitor;

/**
 * Базовый интерфейс посетителя для последовательной обработки элементов входного потока.
 */
public interface Visitor {

    /**
     * Выполняет обработку очередного элемента данных.
     */
    void visit(Object o);
}
