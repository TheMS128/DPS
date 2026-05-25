package com.project.dto.course.labs;

import lombok.Data;

/**
 * DTO для описания файла, прикрепленного к лабораторной работе.
 * <p>
 * Содержит информацию для формирования ссылок на скачивание
 * методических материалов или решений студентов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class LabAttachmentDto {

    /**
     * Идентификатор вложения.
     */
    private Long id;

    /**
     * Исходное имя файла при загрузке.
     */
    private String originalFileName;

    /**
     * Относительный путь к файлу в хранилище сервера.
     */
    private String filePath;
}
