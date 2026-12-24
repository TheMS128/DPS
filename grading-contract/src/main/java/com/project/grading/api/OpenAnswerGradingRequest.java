package com.project.grading.api;

/**
 * Запрос на оценку открытого ответа.
 *
 * @param studentAnswer   ответ студента, может быть пустым
 * @param referenceAnswer эталонный ответ преподавателя
 * @param maxPoints       максимальный балл за вопрос
 */
public record OpenAnswerGradingRequest(String studentAnswer, String referenceAnswer, float maxPoints) {
}
