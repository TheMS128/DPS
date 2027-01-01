package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Результаты теста для преподавателя: студенты с завершёнными попытками, начиная с лучшего балла.
 */
public record TestResultsDto(Long testId, Long subjectId, String testTitle, List<StudentTestResultDto> results) {

    public record StudentTestResultDto(String studentId,
            String studentName,
            String groupName,
            float bestScore,
            int attempts,
            @Nullable Instant lastAttemptAt) {
    }
}
