package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.GapFillAnswer;
import com.project.models.question.GapFillContent;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Пропуски в тексте: полный балл за все верные, с частичным баллом — доля верных.
 */
@Component
class GapFillHandler implements QuestionTypeHandler<GapFillContent, GapFillAnswer> {

    private static final int MAX_GAPS = 50;

    @Override
    public QuestionType type() {
        return QuestionType.GAP_FILL;
    }

    @Override
    public Class<GapFillAnswer> answerClass() {
        return GapFillAnswer.class;
    }

    @Override
    public List<String> validate(GapFillContent content) {
        List<String> errors = new ArrayList<>();
        if (content.fragments().stream().anyMatch(fragment -> fragment.contains(GapText.OPENING))) {
            errors.add("Закройте каждый пропуск скобками ]] на той же строке.");
        } else if (content.gaps().isEmpty()) {
            errors.add("Добавьте хотя бы один пропуск, например [[ответ]].");
        }
        if (content.gaps().stream().anyMatch(List::isEmpty)) {
            errors.add("Укажите верный ответ в каждом пропуске.");
        }
        if (content.gaps().size() > MAX_GAPS) {
            errors.add("В тексте может быть не больше " + MAX_GAPS + " пропусков.");
        }
        if (content.caseSensitive() && content.forgiveTypos()) {
            errors.add(TextMatcher.CASE_AND_TYPOS_ERROR);
        }
        return errors;
    }

    @Override
    public float grade(GapFillContent content, GapFillAnswer answer, int maxPoints) {
        int right = 0;
        for (int i = 0; i < Math.min(content.gaps().size(), answer.values().size()); i++) {
            if (TextMatcher.matchesAny(
                    answer.values().get(i), content.gaps().get(i), content.caseSensitive(), content.forgiveTypos())) {
                right++;
            }
        }
        return Points.allOrShare(right, content.gaps().size(), maxPoints, content.partialCredit());
    }
}
