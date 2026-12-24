package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.ChoiceAnswer;
import com.project.models.question.SingleChoiceContent;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Один верный вариант: полный балл или 0.
 */
@Component
class SingleChoiceHandler implements QuestionTypeHandler<SingleChoiceContent, ChoiceAnswer> {

    @Override
    public QuestionType type() {
        return QuestionType.SINGLE;
    }

    @Override
    public Class<ChoiceAnswer> answerClass() {
        return ChoiceAnswer.class;
    }

    @Override
    public List<String> validate(SingleChoiceContent content) {
        List<String> errors = ChoiceOptions.validate(content.options());
        if (ChoiceOptions.correctCount(content.options()) != 1) {
            errors.add("Для одиночного выбора требуется ровно 1 правильный ответ.");
        }
        return errors;
    }

    @Override
    public SingleChoiceContent arrange(SingleChoiceContent content) {
        return new SingleChoiceContent(ChoiceOptions.shuffled(content.options()));
    }

    @Override
    public float grade(SingleChoiceContent content, ChoiceAnswer answer, int maxPoints) {
        boolean correct = answer.optionIds().size() == 1
                && content.options().stream()
                        .anyMatch(option -> option.correct() && option.id().equals(answer.optionIds().getFirst()));
        return correct ? maxPoints : 0f;
    }
}
