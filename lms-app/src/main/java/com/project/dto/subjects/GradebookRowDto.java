package com.project.dto.subjects;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO для формирования строки в электронной зачетной ведомости.
 * <p>
 * Содержит информацию о текущих успехах конкретного студента,
 * включая автоматические расчеты и ручные правки преподавателя.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GradebookRowDto {

    /**
     * Идентификатор студента.
     */
    private String studentId;

    /**
     * ФИО студента.
     */
    private String studentName;

    /**
     * Название академической группы.
     */
    private String groupName;

    /**
     * Балл, рассчитанный системой на основе тестов и лаб.
     */
    private Float calculatedScore;

    /**
     * Балл, установленный преподавателем поверх системы.
     */
    private Float manualScore;

    /**
     * Текстовое представление итоговой оценки (например, "Отлично").
     */
    private String finalGradeText;

    /**
     * Пояснение к ручной корректировке оценки.
     */
    private String teacherComment;

    /**
     * Флаг утверждения оценки (подпись ведомости).
     */
    private Boolean isSigned;

    /**
     * Признак проходного балла.
     */
    private boolean passing;

    /**
     * Обязательные лабораторные без оценки и непройденные тесты, из-за которых итог нельзя утвердить.
     */
    private List<String> missingWorks;
}
