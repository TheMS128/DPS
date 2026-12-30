package com.project.dto.api;

import com.project.models.enums.QuestionType;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Вопрос в форме преподавателя. Виду вопроса нужна только часть полей, остальные не учитываются.
 *
 * @param options          варианты (SINGLE, MULTIPLE)
 * @param correctAnswer    верно ли утверждение (TRUE_FALSE)
 * @param acceptedAnswers  допустимые ответы, каждый с новой строки (SHORT_ANSWER)
 * @param numericValue     верное число (NUMERIC); строка, потому что преподаватель может ввести запятую
 * @param numericTolerance допустимое отклонение (NUMERIC); пустое значение — 0
 * @param pairs            пары (MATCHING)
 * @param orderedItems     элементы в верном порядке, каждый с новой строки (ORDERING)
 * @param gapText          текст с пропусками вида {@code [[ответ|другой ответ]]} (GAP_FILL)
 * @param referenceAnswer  эталонный ответ (OPEN)
 * @param partialCredit    начислять ли часть баллов (MULTIPLE, MATCHING, ORDERING, GAP_FILL)
 * @param caseSensitive    учитывать ли регистр букв (SHORT_ANSWER, GAP_FILL)
 * @param forgiveTypos     прощать ли опечатки (SHORT_ANSWER, GAP_FILL)
 */
public record QuestionFormDto(QuestionType type,
        @Nullable String text,
        int points,
        List<OptionFormDto> options,
        boolean correctAnswer,
        @Nullable String acceptedAnswers,
        @Nullable String numericValue,
        @Nullable String numericTolerance,
        List<PairFormDto> pairs,
        @Nullable String orderedItems,
        @Nullable String gapText,
        @Nullable String referenceAnswer,
        boolean partialCredit,
        boolean caseSensitive,
        boolean forgiveTypos) {

    /**
     * Отсутствующие списки считает пустыми. Запрос с null внутри списка будет отклонён.
     */
    public QuestionFormDto {
        options = List.copyOf(Objects.requireNonNullElse(options, List.of()));
        pairs = List.copyOf(Objects.requireNonNullElse(pairs, List.of()));
    }

    public record OptionFormDto(@Nullable String text, boolean correct) {
    }

    /**
     * Пара соответствия. Без левой части правая становится лишним вариантом.
     */
    public record PairFormDto(@Nullable String left, @Nullable String right) {
    }
}
