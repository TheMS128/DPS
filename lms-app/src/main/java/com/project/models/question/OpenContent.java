package com.project.models.question;

import com.project.models.enums.QuestionType;

/**
 * Открытый вопрос, ответ на который ИИ сравнивает с эталоном.
 */
public record OpenContent(String referenceAnswer) implements QuestionContent {

    @Override
    public QuestionType type() {
        return QuestionType.OPEN;
    }
}
