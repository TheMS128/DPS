package com.project.models.question;

import java.util.List;

/**
 * Выбранные студентом варианты; для вопроса на порядок — все элементы в порядке студента.
 */
public record ChoiceAnswer(List<String> optionIds) implements AnswerContent {
}
