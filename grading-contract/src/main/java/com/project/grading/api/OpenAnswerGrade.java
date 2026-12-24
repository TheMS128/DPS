package com.project.grading.api;

/**
 * Результат оценки открытого ответа.
 *
 * @param awardedPoints начисленный балл, от 0 до {@code maxPoints} запроса
 */
public record OpenAnswerGrade(float awardedPoints) {
}
