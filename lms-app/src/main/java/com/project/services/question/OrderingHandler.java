package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.ChoiceAnswer;
import com.project.models.question.OrderingContent;
import com.project.models.question.TextItem;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Порядок: полный балл за верную последовательность, с частичным баллом — доля элементов на своих местах.
 */
@Component
class OrderingHandler implements QuestionTypeHandler<OrderingContent, ChoiceAnswer> {

    private static final int MIN_ITEMS = 3;

    @Override
    public QuestionType type() {
        return QuestionType.ORDERING;
    }

    @Override
    public Class<ChoiceAnswer> answerClass() {
        return ChoiceAnswer.class;
    }

    @Override
    public List<String> validate(OrderingContent content) {
        List<String> errors = new ArrayList<>();
        if (content.items().size() < MIN_ITEMS) {
            errors.add("Добавьте минимум " + MIN_ITEMS + " элемента последовательности.");
        }
        if (TextItems.hasDuplicates(content.items())) {
            errors.add("Элементы последовательности не должны повторяться.");
        }
        return errors;
    }

    /**
     * Перемешивает элементы так, чтобы ни один не стоял на своём месте:
     * иначе нетронутый вопрос приносил бы баллы.
     */
    @Override
    public OrderingContent arrange(OrderingContent content) {
        List<String> correct = correctOrder(content);
        List<String> shown = new ArrayList<>(correct);
        do {
            Collections.shuffle(shown);
        } while (countInPlace(correct, shown) > 0);
        return new OrderingContent(content.items(), shown, content.partialCredit());
    }

    @Override
    public float grade(OrderingContent content, ChoiceAnswer answer, int maxPoints) {
        List<String> correct = correctOrder(content);
        return Points.allOrShare(countInPlace(correct, answer.optionIds()), correct.size(), maxPoints, content.partialCredit());
    }

    private static List<String> correctOrder(OrderingContent content) {
        return content.items().stream().map(TextItem::id).toList();
    }

    private static int countInPlace(List<String> correct, List<String> given) {
        int count = 0;
        for (int i = 0; i < Math.min(correct.size(), given.size()); i++) {
            if (correct.get(i).equals(given.get(i))) {
                count++;
            }
        }
        return count;
    }
}
