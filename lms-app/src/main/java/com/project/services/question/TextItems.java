package com.project.services.question;

import com.project.models.question.TextItem;

import java.util.List;

/**
 * Общие правила для вопросов из текстовых элементов.
 */
final class TextItems {

    private TextItems() {
    }

    static boolean hasDuplicates(List<TextItem> items) {
        return items.stream().map(TextItem::text).distinct().count() < items.size();
    }
}
