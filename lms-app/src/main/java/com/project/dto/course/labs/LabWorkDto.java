package com.project.dto.course.labs;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для настройки параметров и содержимого лабораторной работы.
 * <p>
 * Позволяет задавать сроки сдачи, требования и прикреплять методические указания.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class LabWorkDto {

    /**
     * Идентификатор работы.
     */
    private Long id;

    /**
     * Идентификатор предмета-родителя.
     */
    @NotNull(message = "ID предмета обязательно")
    private Long subjectId;

    /**
     * Раздел для нового элемента; без него элемент попадёт в раздел по умолчанию.
     */
    private Long sectionId;

    /**
     * Заголовок лабораторной работы.
     */
    @NotBlank(message = "Название обязательно")
    private String title;

    /**
     * Текстовое описание задания и требований.
     */
    private String description;

    /**
     * Крайний срок сдачи без штрафных баллов (Soft Deadline).
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime deadline;

    /**
     * Новые файлы методических материалов для загрузки.
     */
    private List<MultipartFile> newAttachments = new ArrayList<>();

    /**
     * Список уже существующих материалов.
     */
    private List<LabAttachmentDto> existingAttachments = new ArrayList<>();

    /**
     * Максимально возможный балл за выполнение.
     */
    @NotNull(message = "Максимальный балл обязателен")
    private Integer maxScore = 100;

    /**
     * Является ли работа обязательной для получения зачета/допуска.
     */
    private Boolean isMandatory = true;

    /**
     * Можно ли студенту отправить новую версию решения после оценки.
     */
    private boolean allowChangesAfterGrading;
}
