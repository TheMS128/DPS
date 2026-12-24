package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.MatchingAnswer;
import com.project.models.question.MatchingContent;
import com.project.models.question.TextItem;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Соответствие: полный балл за все верные пары, с частичным баллом — доля верных пар.
 */
@Component
class MatchingHandler implements QuestionTypeHandler<MatchingContent, MatchingAnswer> {

    @Override
    public QuestionType type() {
        return QuestionType.MATCHING;
    }

    @Override
    public Class<MatchingAnswer> answerClass() {
        return MatchingAnswer.class;
    }

    @Override
    public List<String> validate(MatchingContent content) {
        List<String> errors = new ArrayList<>();
        if (content.items().size() < 2) {
            errors.add("Добавьте минимум 2 пары.");
        }
        if (content.options().stream().anyMatch(option -> option.text().isBlank())) {
            errors.add("Заполните правую часть каждой пары.");
        } else if (content.options().size() < 2) {
            errors.add("Справа должно быть минимум 2 разных варианта.");
        }
        if (TextItems.hasDuplicates(content.items())) {
            errors.add("Элементы слева не должны повторяться.");
        }
        return errors;
    }

    @Override
    public MatchingContent arrange(MatchingContent content) {
        List<TextItem> options = new ArrayList<>(content.options());
        Collections.shuffle(options);
        return new MatchingContent(content.items(), options, content.correct(), content.partialCredit());
    }

    @Override
    public float grade(MatchingContent content, MatchingAnswer answer, int maxPoints) {
        long right = content.items().stream()
                .filter(item -> content.correct().get(item.id()).equals(answer.pairs().get(item.id())))
                .count();
        return Points.allOrShare(right, content.items().size(), maxPoints, content.partialCredit());
    }
}
