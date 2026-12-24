package com.project.models.question;

import com.project.models.enums.QuestionType;

/**
 * Утверждение, которое студент признаёт верным или неверным.
 *
 * @param correctAnswer верно ли утверждение
 */
public record TrueFalseContent(boolean correctAnswer) implements QuestionContent {

    @Override
    public QuestionType type() {
        return QuestionType.TRUE_FALSE;
    }
}
