package com.project.dto.api;

import com.project.models.enums.QuestionType;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Тест глазами преподавателя: настройки и список вопросов.
 *
 * @param problems что мешает опубликовать тест; у опубликованного список пуст
 */
public record TestSettingsDto(Long id,
        Long subjectId,
        Long sectionId,
        String title,
        @Nullable Instant deadline,
        @Nullable Integer timeLimitMinutes,
        @Nullable Integer maxAttempts,
        boolean mandatory,
        boolean published,
        List<String> problems,
        List<QuestionSummaryDto> questions) {

    public record QuestionSummaryDto(Long id, QuestionType type, String text, int points) {
    }
}
