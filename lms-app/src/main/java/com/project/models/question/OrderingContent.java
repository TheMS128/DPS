package com.project.models.question;

import com.project.models.enums.QuestionType;

import java.util.List;

/**
 * Порядок: студент расставляет элементы в нужной последовательности.
 *
 * @param items         элементы в верном порядке
 * @param shownOrder    id элементов в порядке показа студенту; пуст, пока вопрос не попал в попытку
 * @param partialCredit начислять ли баллы за каждый элемент на своём месте
 */
public record OrderingContent(List<TextItem> items, List<String> shownOrder, boolean partialCredit) implements QuestionContent {

    @Override
    public QuestionType type() {
        return QuestionType.ORDERING;
    }
}
