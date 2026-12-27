package com.project.services.gradebook;

import java.util.List;

/**
 * Успеваемость студента по предмету.
 *
 * @param score       сумма баллов, не больше {@link GradeScale#MAX_SCORE}
 * @param missingLabs названия обязательных лабораторных без оценки; пока список не пуст, автоматической оценки нет
 */
public record CourseProgress(float score, List<String> missingLabs) {
}
