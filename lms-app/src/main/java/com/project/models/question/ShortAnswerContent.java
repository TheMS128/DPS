package com.project.models.question;

import com.project.models.enums.QuestionType;

import java.util.List;

/**
 * Короткий ответ, который сравнивается с допустимыми вариантами без участия ИИ.
 *
 * @param acceptedAnswers допустимые ответы
 * @param caseSensitive   учитывать ли регистр букв
 * @param forgiveTypos    прощать ли опечатки
 */
public record ShortAnswerContent(List<String> acceptedAnswers,
        boolean caseSensitive,
        boolean forgiveTypos) implements QuestionContent {

    @Override
    public QuestionType type() {
        return QuestionType.SHORT_ANSWER;
    }
}
