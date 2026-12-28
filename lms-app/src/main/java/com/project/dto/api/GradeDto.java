package com.project.dto.api;

import org.jspecify.annotations.Nullable;

/**
 * Оценка версии решения.
 *
 * @param fromDraft заполнил ли преподаватель форму из черновика проверки
 */
public record GradeDto(@Nullable Float score, @Nullable String comment, boolean fromDraft) {
}
