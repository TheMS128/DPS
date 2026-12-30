package com.project.dto.api;

import org.jspecify.annotations.Nullable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Поля формы лекции. Приходят вместе с файлами, поэтому формат — {@code multipart/form-data}.
 *
 * @param sectionId      раздел; без него новая лекция попадёт в раздел по умолчанию, а существующая останется на месте
 * @param files          новые файлы
 * @param removedFileIds файлы, которые нужно удалить; у новой лекции не учитываются
 */
public record LectureFormDto(@Nullable String title,
        @Nullable Long sectionId,
        boolean published,
        @Nullable List<MultipartFile> files,
        @Nullable List<Long> removedFileIds) {
}
