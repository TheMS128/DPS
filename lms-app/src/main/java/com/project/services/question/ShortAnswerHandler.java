package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.ShortAnswerContent;
import com.project.models.question.TextAnswer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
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
        List<String> errors = new ArrayList<>();
        if (content.acceptedAnswers().isEmpty()) {
            errors.add("Укажите хотя бы один допустимый ответ.");
        }
        if (content.caseSensitive() && content.forgiveTypos()) {
            errors.add(TextMatcher.CASE_AND_TYPOS_ERROR);
        }
        return errors;
    }

    @Override
    public float grade(ShortAnswerContent content, TextAnswer answer, int maxPoints) {
        boolean correct = TextMatcher.matchesAny(
                answer.text(), content.acceptedAnswers(), content.caseSensitive(), content.forgiveTypos());
        return correct ? maxPoints : 0f;
    }
}
