package com.project.models.question;

import com.project.models.enums.QuestionType;

import java.util.List;
import java.util.Map;

/**
 * Соответствие: каждому элементу слева студент выбирает вариант справа.
 *
 * @param items         элементы слева
 * @param options       варианты справа без повторов; варианты без пары — лишние, для усложнения
 * @param correct       верные пары: id элемента → id варианта
 * @param partialCredit начислять ли баллы за каждую верную пару
 */
public record MatchingContent(List<TextItem> items,
        List<TextItem> options,
        Map<String, String> correct,
        boolean partialCredit) implements QuestionContent {

    @Override
    public QuestionType type() {
        return QuestionType.MATCHING;
    }
}
