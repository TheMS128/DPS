package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.NumericContent;
import com.project.models.question.TextAnswer;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Числовой ответ: полный балл, если отклонение не больше допустимого.
 */
@Component
class NumericHandler implements QuestionTypeHandler<NumericContent, TextAnswer> {

    @Override
    public QuestionType type() {
        return QuestionType.NUMERIC;
    }

    @Override
    public Class<TextAnswer> answerClass() {
        return TextAnswer.class;
    }

    @Override
    public List<String> validate(NumericContent content) {
        List<String> errors = new ArrayList<>();
        if (content.value() == null) {
            errors.add("Укажите верный ответ числом, например 3,14.");
        }
        if (content.tolerance() == null || content.tolerance().signum() < 0) {
            errors.add("Допустимое отклонение должно быть числом не меньше 0.");
        }
        return errors;
    }

    @Override
    public float grade(NumericContent content, TextAnswer answer, int maxPoints) {
        BigDecimal given = Numbers.parse(answer.text());
        boolean correct = given != null
                && given.subtract(content.value()).abs().compareTo(content.tolerance()) <= 0;
        return correct ? maxPoints : 0f;
    }
}
