package com.project.dto.api;

import org.jspecify.annotations.Nullable;

/**
 * Корректировка итогового балла. Без причины балл не меняется.
 */
public record GradeAdjustmentDto(@Nullable Float score, @Nullable String comment) {
}
