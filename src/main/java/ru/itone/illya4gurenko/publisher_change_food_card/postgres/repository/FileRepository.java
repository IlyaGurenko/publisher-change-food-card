package ru.itone.illya4gurenko.publisher_change_food_card.postgres.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.itone.illya4gurenko.publisher_change_food_card.postgres.entity.File;

/**
 * Spring Data JPA репозиторий для работы с таблицей pom.file в PostgreSQL.
 */
@Repository
public interface FileRepository extends JpaRepository<File, Long> {

    /**
     * Проверяет наличие записи о файле по его имени.
     */
    boolean existsByFilename(String filename);
}
