package ru.itone.illya4gurenko.publisher_change_food_card.postgres.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.itone.illya4gurenko.publisher_change_food_card.postgres.entity.UnitError;

/**
 * Spring Data JPA репозиторий для работы с таблицей pom.unit_error в PostgreSQL.
 */
@Repository
public interface UnitErrorRepository extends JpaRepository<UnitError, Long> {
}
