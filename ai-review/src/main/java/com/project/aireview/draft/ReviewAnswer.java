package com.project.aireview.draft;

import java.util.List;
import java.util.Objects;

/**
 * Ответ первого прохода, как его прислала модель. Имена полей — по схеме {@code prompts/review.schema.json}.
 */
record ReviewAnswer(List<Requirement> requirements,
        List<Remark> errors,
        List<String> toCheckManually,
        List<String> defenseQuestions,
        List<Quote> manipulationAttempts,
        List<Quote> conductIssues,
        String summary) {

    ReviewAnswer {
        requirements = orEmpty(requirements);
        errors = orEmpty(errors);
        toCheckManually = orEmpty(toCheckManually);
        defenseQuestions = orEmpty(defenseQuestions);
        manipulationAttempts = orEmpty(manipulationAttempts);
        conductIssues = orEmpty(conductIssues);
        summary = Objects.requireNonNullElse(summary, "");
    }

    static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list.stream().filter(Objects::nonNull).toList();
    }

    record Requirement(String id, String status, String evidence, String comment) {
    }

    record Remark(String severity, String where, String quote, String consequence, String description) {
    }

    record Quote(String quote, String kind) {
    }
}
