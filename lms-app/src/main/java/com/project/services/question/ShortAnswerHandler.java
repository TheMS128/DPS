package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.ShortAnswerContent;
import com.project.models.question.TextAnswer;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Короткий ответ: полный балл при совпадении с любым из допустимых.
 * <p>
 * Лишние пробелы и разница между «е» и «ё» не учитываются.
 */
@Component
class ShortAnswerHandler implements QuestionTypeHandler<ShortAnswerContent, TextAnswer> {

    @Override
    public QuestionType type() {
        return QuestionType.SHORT_ANSWER;
    }

    @Override
    public Class<TextAnswer> answerClass() {
        return TextAnswer.class;
    }

    @Override
    public List<String> validate(ShortAnswerContent content) {
        if (content.acceptedAnswers().isEmpty()) {
            return List.of("Укажите хотя бы один допустимый ответ.");
        }
        return List.of();
    }

    @Override
    public float grade(ShortAnswerContent content, TextAnswer answer, int maxPoints) {
        boolean correct = TextMatcher.matchesAny(answer.text(), content.acceptedAnswers(), content.caseSensitive());
        return correct ? maxPoints : 0f;
    }
}
