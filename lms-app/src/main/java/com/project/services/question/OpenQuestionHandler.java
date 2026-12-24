package com.project.services.question;

import com.project.grading.api.OpenAnswerGrader;
import com.project.grading.api.OpenAnswerGradingRequest;
import com.project.models.enums.QuestionType;
import com.project.models.question.OpenContent;
import com.project.models.question.TextAnswer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Открытый вопрос: балл выставляет ИИ по близости к эталону.
 */
@Component
@RequiredArgsConstructor
class OpenQuestionHandler implements QuestionTypeHandler<OpenContent, TextAnswer> {

    private final OpenAnswerGrader openAnswerGrader;

    @Override
    public QuestionType type() {
        return QuestionType.OPEN;
    }

    @Override
    public Class<TextAnswer> answerClass() {
        return TextAnswer.class;
    }

    @Override
    public List<String> validate(OpenContent content) {
        if (content.referenceAnswer() == null || content.referenceAnswer().isBlank()) {
            return List.of("Для открытого вопроса обязательно укажите эталонный ответ.");
        }
        return List.of();
    }

    @Override
    public float grade(OpenContent content, TextAnswer answer, int maxPoints) {
        return openAnswerGrader.grade(new OpenAnswerGradingRequest(answer.text(), content.referenceAnswer(), maxPoints))
                .awardedPoints();
    }
}
