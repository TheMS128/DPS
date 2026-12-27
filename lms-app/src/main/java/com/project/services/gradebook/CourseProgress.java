package com.project.services.gradebook;

import java.util.List;

/**
 * Успеваемость студента по предмету.
 *
 * @param score       сумма баллов, не больше {@link GradeScale#MAX_SCORE}
 * @param missingWorks названия обязательных лабораторных без оценки и обязательных тестов без завершённой попытки;
 *                     пока список не пуст, автоматический балл утвердить нельзя
 */
public record CourseProgress(float score, List<String> missingWorks) {
}
