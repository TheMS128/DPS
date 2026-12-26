package com.project.dto.course.labs;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO с подробной информацией о сдаче лабораторной работы студентом.
 * <p>
 * Объединяет данные о студенте, времени сдачи и прикрепленных файлах решения.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class LabSubmissionDto {

    /**
     * Идентификатор попытки сдачи.
     */
    private Long id;

    /**
     * Идентификатор самой лабораторной работы.
     */
    private Long labWorkId;

    /**
     * UUID студента.
     */
    private String studentId;

    /**
     * ФИО студента.
     */
    private String studentName;

    /**
     * Группа студента.
     */
    private String groupName;

    /**
     * Точное время загрузки решения на сервер.
     */
    private LocalDateTime submissionTime;

    /**
     * Признак того, что работа сдана после дедлайна.
     */
    private Boolean isLate;

    /**
     * Текущий балл за работу (если проверена).
     */
    private Float score;

    /**
     * Отзыв преподавателя.
     */
    private String teacherComment;

    /**
     * Файлы заменены уже после оценки.
     */
    private boolean changedAfterGrading;

    /**
     * Список файлов, отправленных студентом.
     */
    private List<LabAttachmentDto> files = new ArrayList<>();
}
