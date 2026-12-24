package com.project.models.question;

import java.util.List;

/**
 * Выбранные студентом варианты.
 */
public record ChoiceAnswer(List<String> optionIds) implements AnswerContent {
}
