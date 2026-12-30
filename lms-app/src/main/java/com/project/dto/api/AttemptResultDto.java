package com.project.dto.api;

import java.time.Instant;

/**
 * Результат завершённой попытки.
 */
public record AttemptResultDto(Long id,
        Long testId,
        String testTitle,
        Long subjectId,
        Instant finishedAt,
        float score) {
}
