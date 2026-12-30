package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Настройки лабораторной в форме преподавателя.
 *
 * @param files методические материалы
 */
public record LabSettingsDto(Long id,
        Long subjectId,
        Long sectionId,
        String title,
        @Nullable String description,
        @Nullable Instant deadline,
        int maxScore,
        boolean mandatory,
        boolean allowChangesAfterGrading,
        boolean published,
        List<FileDto> files) {
}
