package com.project.dto.api;

import com.project.models.enums.DraftDecision;
import com.project.review.ReviewDraft;
import org.jspecify.annotations.Nullable;

/**
 * Черновик проверки для преподавателя.
 *
 * @param problem  почему черновика нет или он задерживается
 * @param score    предлагаемый балл; {@code null}, если предлагать его не по чему
 * @param comment  предлагаемый комментарий студенту
 * @param content  сам черновик, когда он готов
 */
public record DraftDto(Status status,
        @Nullable String problem,
        @Nullable DraftDecision decision,
        @Nullable Float score,
        @Nullable String comment,
        @Nullable ReviewDraft content) {

    public enum Status { WAITING, READY, FAILED }
}
