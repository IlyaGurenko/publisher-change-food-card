package ru.itone.illya4gurenko.publisher_change_food_card.oracle.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.itone.illya4gurenko.publisher_change_food_card.oracle.entity.GruVistaTab;

/**
 * Spring Data JPA репозиторий для работы с таблицей GRU.GRU_VISTA_TAB в Oracle.
 */
@Repository
public interface GruVistaTabRepository extends JpaRepository<GruVistaTab, Long> {

    /**
     * Удаляет все записи проводок, относящиеся к указанному идентификатору файла.
     */
    @Transactional("oracleTransactionManager")
    @Modifying
    void deleteByFileId(Long fileId);
}
