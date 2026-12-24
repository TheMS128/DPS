package com.project.dto.course.labs;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * DTO для передачи оценки за выполненную лабораторную работу.
 * <p>
 * Используется преподавателем в процессе проверки сданного решения.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class GradeLabDto {

    /**
     * Идентификатор записи о сдаче работы студентом.
     */
    @NotNull(message = "ID решения обязательно")
    private Long submissionId;

    /**
     * Выставленный балл за работу.
     */
    @NotNull(message = "Оценка обязательна")
    private Float score;

    /**
     * Рецензия или замечания преподавателя по работе.
     */
    private String teacherComment;
}
