package ru.itone.illya4gurenko.publisher_change_food_card.config;

import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * Конфигурация источника данных для подключения к базе данных PostgreSQL.
 */
@Configuration
public class PostgresDatasourceConfiguration {

    /**
     * Создаёт и привязывает свойства подключения к базе данных PostgreSQL.
     */
    @Bean
    @ConfigurationProperties("spring.datasource.postgres")
    public DataSourceProperties postgresDataSourceProperties() {
        return new DataSourceProperties();
    }

    /**
     * Создаёт пул соединений DataSource для базы данных PostgreSQL.
     */
    @Bean
    public DataSource postgresDataSource() {
        return postgresDataSourceProperties()
                .initializeDataSourceBuilder()
                .build();
    }
}
