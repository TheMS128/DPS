package com.project.dto.api;

/**
 * Сохранённый вопрос вместе с верными ответами. Только для преподавателя.
 */
public record QuestionEditDto(Long id, Long testId, QuestionFormDto question) {
}
