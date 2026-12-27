package com.project.dto.subjects;

import java.util.List;

/**
 * Успеваемость студента на странице курса.
 *
 * @param score       накопленный балл, а после утверждения ведомости — итоговый
 * @param missingLabs обязательные лабораторные без оценки; после утверждения список пуст
 * @param finalGrade  итоговая оценка или null, пока преподаватель её не утвердил
 */
public record StudentGradeDto(float score, List<String> missingLabs, String finalGrade) {
}
