package ru.itone.illya4gurenko.publisher_change_food_card;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Основной класс запуска приложения app-publisher.
 */
@SpringBootApplication
@EnableScheduling
public class PublisherChangeFoodCardApplication {

    /**
     * Запускает Spring Boot приложение.
     */
    public static void main(String[] args) {
        SpringApplication.run(PublisherChangeFoodCardApplication.class, args);
    }
}
