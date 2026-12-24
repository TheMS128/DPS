package com.project.services.question;

import lombok.Getter;

import java.util.List;

/**
 * Файл с вопросами не принят. Содержит ошибки, понятные преподавателю.
 */
@Getter
public class QuestionImportException extends Exception {

    private final List<String> errors;

    public QuestionImportException(List<String> errors) {
        super("Question import rejected, errors: " + errors.size());
        this.errors = List.copyOf(errors);
    }
}
