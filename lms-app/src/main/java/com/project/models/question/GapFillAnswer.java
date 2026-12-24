package com.project.models.question;

import java.util.List;

/**
 * Слова, вписанные студентом, по порядку пропусков; пустая строка — пропуск не заполнен.
 */
public record GapFillAnswer(List<String> values) implements AnswerContent {
}
