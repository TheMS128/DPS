package com.project.dto.course.tests;

import com.project.models.enums.ContentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

/**
 * DTO для настройки параметров теста и его метаданных.
 * <p>
 * Описывает бизнес-правила теста: сроки, лимиты времени,
 * количество попыток и статус видимости.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class TestDto {

    /**
     * Идентификатор теста.
     */
    private Long id;

    /**
     * Идентификатор предмета-владельца.
     */
    private Long subjectId;

    /**
     * Раздел для нового элемента; без него элемент попадёт в раздел по умолчанию.
     */
    private Long sectionId;

    /**
     * Название теста.
     */
    @NotBlank(message = "Название теста обязательно")
    private String title;

    /**
     * Крайний срок, до которого тест доступен для прохождения.
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime deadline;

    /**
     * Продолжительность тестирования (в минутах).
     */
    private Integer timeLimitMinutes;

    /**
     * Максимально допустимое количество попыток для одного студента.
     */
    private Integer maxAttempts;

    /**
     * Статус публикации (Скрыт/Опубликован).
     */
    private ContentStatus status = ContentStatus.HIDDEN;

    /**
     * Является ли прохождение теста обязательным для аттестации.
     */
    @NotNull(message = "Укажите, является ли тест обязательным")
    private Boolean isMandatory = true;
}
