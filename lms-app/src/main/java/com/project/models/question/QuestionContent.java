package com.project.models.question;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.project.models.enums.QuestionType;

/**
 * Содержимое вопроса: варианты, эталон и настройки проверки.
 * <p>
 * Хранится в БД как JSON, поле {@code type} определяет вид вопроса.
 * Новый вид — это новая запись здесь и обработчик {@code QuestionTypeHandler}.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = SingleChoiceContent.class, name = "SINGLE"),
        @JsonSubTypes.Type(value = MultipleChoiceContent.class, name = "MULTIPLE"),
        @JsonSubTypes.Type(value = TrueFalseContent.class, name = "TRUE_FALSE"),
        @JsonSubTypes.Type(value = ShortAnswerContent.class, name = "SHORT_ANSWER"),
        @JsonSubTypes.Type(value = NumericContent.class, name = "NUMERIC"),
        @JsonSubTypes.Type(value = MatchingContent.class, name = "MATCHING"),
        @JsonSubTypes.Type(value = OrderingContent.class, name = "ORDERING"),
        @JsonSubTypes.Type(value = GapFillContent.class, name = "GAP_FILL"),
        @JsonSubTypes.Type(value = OpenContent.class, name = "OPEN")
})
public sealed interface QuestionContent permits SingleChoiceContent, MultipleChoiceContent,
        TrueFalseContent, ShortAnswerContent, NumericContent,
        MatchingContent, OrderingContent, GapFillContent, OpenContent {

    /**
     * Вид вопроса, которому соответствует содержимое.
     */
    QuestionType type();
}
