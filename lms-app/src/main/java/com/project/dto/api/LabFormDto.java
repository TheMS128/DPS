package com.project.dto.api;

import org.jspecify.annotations.Nullable;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;

/**
 * Поля формы лабораторной. Приходят вместе с файлами, поэтому формат — {@code multipart/form-data}.
 *
 * @param sectionId                раздел; без него новая работа попадёт в раздел по умолчанию, а существующая останется на месте
 * @param allowChangesAfterGrading можно ли студенту отправить новую версию решения после оценки
 * @param files                    новые методические материалы
 * @param removedFileIds           материалы, которые нужно удалить; у новой работы не учитываются
 */
public record LabFormDto(@Nullable String title,
        @Nullable String description,
        @Nullable Long sectionId,
        @Nullable Instant deadline,
        @Nullable Integer maxScore,
        boolean mandatory,
        boolean allowChangesAfterGrading,
        boolean published,
        @Nullable List<MultipartFile> files,
        @Nullable List<Long> removedFileIds) {
}
