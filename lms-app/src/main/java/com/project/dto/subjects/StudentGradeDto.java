package com.project.dto.subjects;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO для отображения текущей успеваемости в личном кабинете студента.
 * <p>
 * Используется для визуализации прогресса по конкретной дисциплине.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StudentGradeDto {

    /**
     * Текущий накопленный балл студента.
     */
    private Float currentScore;

    /**
     * Флаг выполнения всех обязательных лабораторных работ.
     */
    private Boolean isAllMandatoryLabsSubmitted;

    /**
     * Прогнозируемая или итоговая оценка строкой.
     */
    private String finalGrade;
}
