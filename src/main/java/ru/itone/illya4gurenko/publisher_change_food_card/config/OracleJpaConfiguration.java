package ru.itone.illya4gurenko.publisher_change_food_card.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.orm.jpa.EntityManagerFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Primary;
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
 * Конфигурация JPA и менеджера транзакций для работы с сущностями базы данных Oracle.
 */
@Configuration
@EnableTransactionManagement
@EnableJpaRepositories(
        basePackages = "ru.itone.illya4gurenko.publisher_change_food_card.oracle.repository",
        entityManagerFactoryRef = "oracleEntityManagerFactory",
        transactionManagerRef = "oracleTransactionManager"
)
public class OracleJpaConfiguration {

    /**
     * Создаёт фабрику EntityManager для сущностей Oracle после выполнения миграций Liquibase.
     */
    @Bean
    @Primary
    @DependsOn("oracleLiquibase")
    public LocalContainerEntityManagerFactoryBean oracleEntityManagerFactory(
            @Qualifier("oracleDataSource") DataSource dataSource,
            EntityManagerFactoryBuilder builder) {

        Map<String, Object> properties = new HashMap<>();

        properties.put(
                "hibernate.dialect",
                "org.hibernate.dialect.OracleDialect"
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
                        "ru.itone.illya4gurenko.publisher_change_food_card.oracle.entity"
                )
                .persistenceUnit("oracle")
                .properties(properties)
                .build();
    }

    /**
     * Создаёт основной менеджер транзакций JPA для базы данных Oracle.
     */
    @Bean
    @Primary
    public PlatformTransactionManager oracleTransactionManager(
            @Qualifier("oracleEntityManagerFactory") LocalContainerEntityManagerFactoryBean oracleEntityManagerFactory) {
        return new JpaTransactionManager(Objects.requireNonNull(oracleEntityManagerFactory.getObject()));
    }
}
