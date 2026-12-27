package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Начатая попытка прохождения теста.
 *
 * @param secondsLeft сколько секунд осталось до конца попытки; null, если лимита времени нет
 */
public record AttemptDto(Long id,
        Long testId,
        String title,
        @Nullable Long secondsLeft,
        List<AttemptQuestionDto> questions) {
}
