package ru.itone.illya4gurenko.publisher_change_food_card;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Disabled("Requires running Oracle and PostgreSQL; full context load is covered by ContextLoadsTest in integrationTest")
class PublisherChangeFoodCardApplicationTests {

    @Test
    void contextLoads() {
    }
}
