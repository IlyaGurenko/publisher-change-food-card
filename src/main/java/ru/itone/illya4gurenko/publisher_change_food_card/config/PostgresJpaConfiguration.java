package ru.itone.illya4gurenko.publisher_change_food_card.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.orm.jpa.EntityManagerFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Конфигурация JPA и менеджера транзакций для работы с сущностями базы данных PostgreSQL.
 */
@Configuration
@EnableTransactionManagement
@EnableJpaRepositories(
        basePackages = "ru.itone.illya4gurenko.publisher_change_food_card.postgres.repository",
        entityManagerFactoryRef = "postgresEntityManagerFactory",
        transactionManagerRef = "postgresTransactionManager"
)
public class PostgresJpaConfiguration {

    /**
     * Создаёт фабрику EntityManager для сущностей PostgreSQL после выполнения миграций Liquibase.
     */
    @Bean
    @DependsOn("postgresLiquibase")
    public LocalContainerEntityManagerFactoryBean postgresEntityManagerFactory(
            @Qualifier("postgresDataSource") DataSource dataSource,
            EntityManagerFactoryBuilder builder) {

        Map<String, Object> properties = new HashMap<>();

        properties.put(
                "hibernate.dialect",
                "org.hibernate.dialect.PostgreSQLDialect"
        );

        properties.put(
                "hibernate.archive.scanner",
                "org.hibernate.boot.archive.scan.internal.DisabledScanner"
        );

        properties.put(
                "hibernate.hbm2ddl.auto",
                "validate"
        );

        return builder
                .dataSource(dataSource)
                .packages(
                        "ru.itone.illya4gurenko.publisher_change_food_card.postgres.entity"
                )
                .persistenceUnit("postgres")
                .properties(properties)
                .build();
    }

    /**
     * Создаёт менеджер транзакций JPA для базы данных PostgreSQL.
     */
    @Bean
    public PlatformTransactionManager postgresTransactionManager(
            @Qualifier("postgresEntityManagerFactory") LocalContainerEntityManagerFactoryBean postgresEntityManagerFactory) {
        return new JpaTransactionManager(Objects.requireNonNull(postgresEntityManagerFactory.getObject()));
    }
}
