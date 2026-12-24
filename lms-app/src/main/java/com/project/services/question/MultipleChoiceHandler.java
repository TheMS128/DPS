package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.ChoiceAnswer;
import com.project.models.question.ChoiceOption;
import com.project.models.question.MultipleChoiceContent;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Несколько верных вариантов.
 * <p>
 * Без частичного балла нужен точный набор. С частичным каждый лишний вариант
 * отменяет один верный, чтобы выбор всех вариантов сразу не приносил баллов.
 */
@Component
class MultipleChoiceHandler implements QuestionTypeHandler<MultipleChoiceContent, ChoiceAnswer> {

    @Override
    public QuestionType type() {
        return QuestionType.MULTIPLE;
    }

    @Override
    public Class<ChoiceAnswer> answerClass() {
        return ChoiceAnswer.class;
    }

    @Override
    public List<String> validate(MultipleChoiceContent content) {
        List<String> errors = ChoiceOptions.validate(content.options());
        if (ChoiceOptions.correctCount(content.options()) < 1) {
            errors.add("Для множественного выбора требуется минимум 1 правильный ответ.");
        }
        return errors;
    }

    @Override
    public MultipleChoiceContent arrange(MultipleChoiceContent content) {
        return new MultipleChoiceContent(ChoiceOptions.shuffled(content.options()), content.partialCredit());
    }

    @Override
    public float grade(MultipleChoiceContent content, ChoiceAnswer answer, int maxPoints) {
        Set<String> selected = new HashSet<>(answer.optionIds());
        int right = 0;
        int wrong = 0;
        for (ChoiceOption option : content.options()) {
            if (selected.contains(option.id())) {
                if (option.correct()) {
                    right++;
                } else {
                    wrong++;
                }
            }
        }
        long total = ChoiceOptions.correctCount(content.options());
        if (right == total && wrong == 0) {
            return maxPoints;
        }
        if (!content.partialCredit()) {
            return 0f;
        }
        return Points.share(right - wrong, total, maxPoints);
    }
}
