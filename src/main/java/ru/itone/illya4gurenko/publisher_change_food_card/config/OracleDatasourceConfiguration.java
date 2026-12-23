package ru.itone.illya4gurenko.publisher_change_food_card.config;

import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;

/**
 * Конфигурация источника данных для подключения к базе данных Oracle.
 */
@Configuration
public class OracleDatasourceConfiguration {

    /**
     * Создаёт и привязывает свойства подключения к базе данных Oracle.
     */
    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource.oracle")
    public DataSourceProperties oracleDataSourceProperties() {
        return new DataSourceProperties();
    }

    /**
     * Создаёт основной пул соединений DataSource для базы данных Oracle.
     */
    @Bean(name = "oracleDataSource")
    @Primary
    public DataSource oracleDataSource() {
        return oracleDataSourceProperties()
                .initializeDataSourceBuilder()
                .build();
    }
}
