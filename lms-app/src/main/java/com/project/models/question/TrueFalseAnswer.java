package com.project.models.question;

/**
 * Решение студента, верно ли утверждение.
 */
public record TrueFalseAnswer(boolean value) implements AnswerContent {
}
