package com.project.dto.api;

import java.time.LocalDateTime;

/**
 * Результат завершённой попытки.
 */
public record AttemptResultDto(Long id,
        Long testId,
        String testTitle,
        Long subjectId,
        LocalDateTime finishedAt,
        float score) {
}
