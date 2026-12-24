package com.project.services.question;

import com.project.models.question.ChoiceOption;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Общие правила для вопросов с вариантами ответа.
 */
final class ChoiceOptions {

    private ChoiceOptions() {
    }

    static List<String> validate(List<ChoiceOption> options) {
        List<String> errors = new ArrayList<>();
        if (options.size() < 2) {
            errors.add("Добавьте минимум 2 варианта ответа.");
        }
        if (options.stream().anyMatch(option -> option.text() == null || option.text().isBlank())) {
            errors.add("Заполните текст всех вариантов ответа.");
        }
        return errors;
    }

    static long correctCount(List<ChoiceOption> options) {
        return options.stream().filter(ChoiceOption::correct).count();
    }

    static List<ChoiceOption> shuffled(List<ChoiceOption> options) {
        List<ChoiceOption> result = new ArrayList<>(options);
        Collections.shuffle(result);
        return result;
    }
}
