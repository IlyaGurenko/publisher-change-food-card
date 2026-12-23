package ru.itone.illya4gurenko.publisher_change_food_card.dao;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import ru.itone.illya4gurenko.publisher_change_food_card.config.ConstantsUtils;
import ru.itone.illya4gurenko.publisher_change_food_card.metrics.PublisherMetrics;
import ru.itone.illya4gurenko.publisher_change_food_card.oracle.entity.GruVistaTab;
import ru.itone.illya4gurenko.publisher_change_food_card.oracle.repository.GruVistaTabRepository;
import ru.itone.illya4gurenko.publisher_change_food_card.service.visitor.dto.ProcType;
import ru.itone.illya4gurenko.publisher_change_food_card.service.visitor.dto.Type;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

/**
 * DAO-компонент для сохранения бизнес-проводок в таблицу GRU.GRU_VISTA_TAB базы данных Oracle.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class GruDao {

    private final GruVistaTabRepository gruVistaTabRepository;
    private final MeterRegistry meterRegistry;

    /**
     * Формирует и сохраняет запись проводки в Oracle с генерацией 18-значного идентификатора и обновлением метрик.
     */
    public GruVistaTab save(String account, BigDecimal amount, Type operation, Long pomId, Long fileId, ProcType focType, LocalDateTime focTs) {
        GruVistaTab entity = new GruVistaTab();
        entity.setSystemAccount(account);
        entity.setCurrency(ConstantsUtils.GRU_CURRENCY);
        entity.setXalfa(amount);
        entity.setOperation(operation);
        entity.setTimeStamp(LocalDateTime.now());
        entity.setPomId(pomId);
        entity.setUterrario(generateRandom18Digits());
        entity.setOldTBal(null);
        entity.setNewTBal(null);
        entity.setAddInfo(operationTranslate(operation));
        entity.setFileId(fileId);
        entity.setFocStatus(ConstantsUtils.GRU_FOC_STATUS_WAIT);
        entity.setFocType(focType);
        entity.setFocTS(focTs);

        try {
            GruVistaTab saved = gruVistaTabRepository.save(entity);
            meterRegistry.counter("itone_publisher_records_total",
                    "target", PublisherMetrics.TARGET_ORACLE, "result", "success").increment();
            return saved;
        } catch (RuntimeException e) {
            log.error("Failed to save record to Oracle GRU_VISTA_TAB: fileId={}, pomId={}", fileId, pomId, e);
            meterRegistry.counter("itone_publisher_records_total",
                    "target", PublisherMetrics.TARGET_ORACLE, "result", "error").increment();
            throw e;
        }
    }

    /**
     * Генерирует случайное 18-значное число для поля uterrario.
     */
    private long generateRandom18Digits() {
        return ThreadLocalRandom.current().nextLong(100_000_000_000_000_000L, 1_000_000_000_000_000_000L);
    }

    /**
     * Преобразует код типа операции в текстовое описание для поля addInfo.
     */
    private String operationTranslate(Type type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case ZR -> ConstantsUtils.ADD_INFO_ZR;
            case CR -> ConstantsUtils.ADD_INFO_CR;
            case DR -> ConstantsUtils.ADD_INFO_DR;
        };
    }
}
