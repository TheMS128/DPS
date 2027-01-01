package com.project.dto.course.tests;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * DTO с результатами прохождения теста конкретным студентом.
 * <p>
 * Используется в отчетах преподавателя для анализа успеваемости
 * и отображения истории попыток.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class StudentResultDto {

    /**
     * Идентификатор студента.
     */
    private String studentId;

    /**
     * ФИО студента.
     */
    private String studentName;

    /**
     * Название группы студента.
     */
    private String groupName;

    /**
     * Общее количество предпринятых попыток.
     */
    private int attemptsCount;

    /**
     * Максимальный балл, достигнутый за все попытки.
     */
    private Float bestScore;

    /**
     * Дата и время совершения последней попытки.
     */
    private LocalDateTime lastAttemptDate;

    /**
     * Флаг успешного прохождения (достижения порога).
     */
    private boolean isPassed;
}
