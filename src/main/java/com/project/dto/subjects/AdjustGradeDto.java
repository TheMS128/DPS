package com.project.dto.subjects;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * DTO для ручной корректировки итогового балла студента преподавателем.
 * <p>
 * Позволяет переопределить автоматически рассчитанный системой балл
 * с обязательным указанием причины изменения.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class AdjustGradeDto {

    /**
     * Идентификатор учебной дисциплины.
     */
    @NotNull
    private Long subjectId;

    /**
     * Уникальный идентификатор студента (UUID).
     */
    @NotNull
    private String studentId;

    /**
     * Новое значение балла, устанавливаемое вручную.
     */
    @NotNull
    private Float manualScore;

    /**
     * Комментарий преподавателя, обосновывающий корректировку.
     */
    @NotNull
    private String teacherComment;
}
