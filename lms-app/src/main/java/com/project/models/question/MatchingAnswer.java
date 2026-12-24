package com.project.models.question;

import java.util.Map;

/**
 * Пары, составленные студентом: id элемента → id варианта.
 */
public record MatchingAnswer(Map<String, String> pairs) implements AnswerContent {
}
