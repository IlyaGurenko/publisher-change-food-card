package ru.itone.illya4gurenko.publisher_change_food_card.base;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@DisplayName("Тесты загрузки контекста Spring")
class ContextLoadsTest extends BaseIntegrationTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    @DisplayName("Успешная инициализация контекста приложения")
    void contextLoads() {
        assertNotNull(applicationContext, "Spring ApplicationContext success init");
    }
}
