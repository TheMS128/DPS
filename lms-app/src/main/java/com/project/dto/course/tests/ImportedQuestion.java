package com.project.dto.course.tests;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Вопрос в файле импорта.
 * <p>
 * Формат отделён от хранимого содержимого вопроса: в нём нет внутренних идентификаторов,
 * а поле {@code type} выбирает только один из перечисленных здесь видов.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ImportedQuestion.Single.class, name = "SINGLE"),
        @JsonSubTypes.Type(value = ImportedQuestion.Multiple.class, name = "MULTIPLE"),
        @JsonSubTypes.Type(value = ImportedQuestion.TrueFalse.class, name = "TRUE_FALSE"),
        @JsonSubTypes.Type(value = ImportedQuestion.ShortAnswer.class, name = "SHORT_ANSWER"),
        @JsonSubTypes.Type(value = ImportedQuestion.Numeric.class, name = "NUMERIC"),
        @JsonSubTypes.Type(value = ImportedQuestion.Matching.class, name = "MATCHING"),
        @JsonSubTypes.Type(value = ImportedQuestion.Ordering.class, name = "ORDERING"),
        @JsonSubTypes.Type(value = ImportedQuestion.GapFill.class, name = "GAP_FILL"),
        @JsonSubTypes.Type(value = ImportedQuestion.Open.class, name = "OPEN")
})
public sealed interface ImportedQuestion {

    /**
     * Формулировка вопроса.
     */
    String text();

    /**
     * Баллы; если не указаны — 1.
     */
    Integer points();

    record Option(String text, boolean correct) {
    }

    record Pair(String left, String right) {
    }

    record Single(String text, Integer points, List<Option> options) implements ImportedQuestion {
    }

    record Multiple(String text, Integer points, List<Option> options, boolean partialCredit) implements ImportedQuestion {
    }

    record TrueFalse(String text, Integer points, Boolean correct) implements ImportedQuestion {
    }

    record ShortAnswer(String text, Integer points, List<String> answers, boolean caseSensitive, boolean forgiveTypos)
            implements ImportedQuestion {
    }

    record Numeric(String text, Integer points, BigDecimal value, BigDecimal tolerance) implements ImportedQuestion {
    }

    record Matching(String text, Integer points, List<Pair> pairs, boolean partialCredit) implements ImportedQuestion {
    }

    record Ordering(String text, Integer points, List<String> items, boolean partialCredit) implements ImportedQuestion {
    }

    record GapFill(String text, Integer points, String gapText, boolean caseSensitive, boolean forgiveTypos, boolean partialCredit)
            implements ImportedQuestion {
    }

    record Open(String text, Integer points, String referenceAnswer) implements ImportedQuestion {
    }
}
