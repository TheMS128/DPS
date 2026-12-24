package com.project.models.question;

import com.project.models.enums.QuestionType;

import java.util.List;

/**
 * Вопрос с несколькими верными вариантами.
 *
 * @param options       варианты ответа
 * @param partialCredit начислять ли часть баллов за неполный ответ
 */
public record MultipleChoiceContent(List<ChoiceOption> options, boolean partialCredit) implements QuestionContent {

    @Override
    public QuestionType type() {
        return QuestionType.MULTIPLE;
    }
}
