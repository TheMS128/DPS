package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Настройки теста из формы преподавателя.
 *
 * @param sectionId        раздел; без него новый тест попадёт в раздел по умолчанию, а существующий останется на месте
 * @param timeLimitMinutes ограничение времени; {@code null} — без ограничения
 * @param maxAttempts      число попыток; {@code null} — без ограничения
 */
public record TestFormDto(@Nullable String title,
        @Nullable Long sectionId,
        @Nullable Instant deadline,
        @Nullable Integer timeLimitMinutes,
        @Nullable Integer maxAttempts,
        boolean mandatory,
        boolean published) {
}
