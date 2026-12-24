package com.project.models.question;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/**
 * Ответ студента на вопрос. Хранится в БД как JSON; один формат может подходить нескольким видам вопросов.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ChoiceAnswer.class, name = "CHOICE"),
        @JsonSubTypes.Type(value = TrueFalseAnswer.class, name = "TRUE_FALSE"),
        @JsonSubTypes.Type(value = MatchingAnswer.class, name = "MATCHING"),
        @JsonSubTypes.Type(value = GapFillAnswer.class, name = "GAP_FILL"),
        @JsonSubTypes.Type(value = TextAnswer.class, name = "TEXT")
})
public sealed interface AnswerContent permits ChoiceAnswer, TrueFalseAnswer, MatchingAnswer, GapFillAnswer, TextAnswer {
}
