package ru.itone.illya4gurenko.publisher_change_food_card;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Disabled("Требует запущенных Oracle и PostgreSQL; полная загрузка контекста проверяется в ContextLoadsTest (integrationTest)")
@DisplayName("Тесты запуска приложения PublisherChangeFoodCardApplication")
class PublisherChangeFoodCardApplicationTests {

    @Test
    @DisplayName("Загрузка контекста Spring Boot приложения")
    void contextLoads() {
    }
}
