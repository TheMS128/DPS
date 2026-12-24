package com.project.models.question;

import com.project.models.enums.QuestionType;

import java.util.List;

/**
 * Вопрос с одним верным вариантом.
 */
public record SingleChoiceContent(List<ChoiceOption> options) implements QuestionContent {

    @Override
    public QuestionType type() {
        return QuestionType.SINGLE;
    }
}
