package com.project.dto.subjects;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Успеваемость студента на странице курса.
 *
 * @param score       накопленный балл, а после утверждения ведомости — итоговый
 * @param missingWorks обязательные лабораторные без оценки и непройденные тесты; после утверждения список пуст
 * @param finalGrade  итоговая оценка или null, пока преподаватель её не утвердил
 */
public record StudentGradeDto(float score, List<String> missingWorks, @Nullable String finalGrade) {
}
