package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Страница теста: условия и попытки пользователя.
 *
 * @param canTake          можно ли начать тест или продолжить начатую попытку
 * @param hasActiveAttempt есть ли незавершённая попытка
 * @param results          завершённые попытки, начиная с последней
 */
public record TestPageDto(Long id,
        Long subjectId,
        String subjectTitle,
        String title,
        boolean hidden,
        @Nullable Integer timeLimitMinutes,
        @Nullable Integer maxAttempts,
        @Nullable LocalDateTime deadline,
        int attemptsUsed,
        boolean canTake,
        boolean hasActiveAttempt,
        List<AttemptResultDto> results) {
}
