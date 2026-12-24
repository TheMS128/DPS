package com.project.models.question;

import com.project.models.enums.QuestionType;

import java.math.BigDecimal;

/**
 * Вопрос, ответ на который — число.
 *
 * @param value     верное значение; {@code null}, если преподаватель ввёл не число
 * @param tolerance допустимое отклонение в обе стороны; {@code null}, если введено не число
 */
public record NumericContent(BigDecimal value, BigDecimal tolerance) implements QuestionContent {

    @Override
    public QuestionType type() {
        return QuestionType.NUMERIC;
    }
}
