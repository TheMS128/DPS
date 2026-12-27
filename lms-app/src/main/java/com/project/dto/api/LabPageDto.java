package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Страница лабораторной работы: задание и решение пользователя.
 *
 * @param hidden      скрыта ли работа от студентов
 * @param canSubmit   можно ли отправить решение или его новую версию
 * @param accept      принимаемые типы файлов для поля выбора: «.docx,.pdf»
 * @param score       действующая оценка: у последней проверенной версии
 * @param versions    версии решения, начиная с последней
 */
public record LabPageDto(Long id,
        Long subjectId,
        String subjectTitle,
        String title,
        @Nullable String description,
        boolean hidden,
        boolean mandatory,
        int maxScore,
        @Nullable LocalDateTime deadline,
        List<FileDto> attachments,
        boolean canSubmit,
        String accept,
        @Nullable Float score,
        List<LabVersionDto> versions) {
}
