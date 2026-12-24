package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.TrueFalseAnswer;
import com.project.models.question.TrueFalseContent;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Верно или неверно: полный балл или 0.
 */
@Component
class TrueFalseHandler implements QuestionTypeHandler<TrueFalseContent, TrueFalseAnswer> {

    @Override
    public QuestionType type() {
        return QuestionType.TRUE_FALSE;
    }

    @Override
    public Class<TrueFalseAnswer> answerClass() {
        return TrueFalseAnswer.class;
    }

    @Override
    public List<String> validate(TrueFalseContent content) {
        return List.of();
    }

    @Override
    public float grade(TrueFalseContent content, TrueFalseAnswer answer, int maxPoints) {
        return answer.value() == content.correctAnswer() ? maxPoints : 0f;
    }
}
