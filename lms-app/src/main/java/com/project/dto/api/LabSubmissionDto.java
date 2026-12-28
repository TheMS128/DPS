package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Решение студента на странице проверки.
 *
 * @param versions версии, начиная с последней; хотя бы одна есть всегда
 * @param draft    черновик проверки последней версии
 */
public record LabSubmissionDto(Long id,
        String studentName,
        @Nullable String groupName,
        List<LabVersionDto> versions,
        @Nullable DraftDto draft) {
}
