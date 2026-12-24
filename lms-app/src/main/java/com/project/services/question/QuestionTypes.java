package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.AnswerContent;
import com.project.models.question.QuestionContent;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Выбирает обработчик по виду вопроса. Единственная точка входа к правилам видов.
 */
@Component
public class QuestionTypes {

    private final Map<QuestionType, QuestionTypeHandler<?, ?>> handlers = new EnumMap<>(QuestionType.class);

    public QuestionTypes(List<QuestionTypeHandler<?, ?>> handlers) {
        handlers.forEach(handler -> {
            if (this.handlers.put(handler.type(), handler) != null) {
                throw new IllegalStateException("Несколько обработчиков для вида вопроса " + handler.type());
            }
        });
        for (QuestionType type : QuestionType.values()) {
            if (!this.handlers.containsKey(type)) {
                throw new IllegalStateException("Нет обработчика для вида вопроса " + type);
            }
        }
    }

    public List<String> validate(QuestionContent content) {
        return handler(content).validate(content);
    }

    public QuestionContent arrange(QuestionContent content) {
        return handler(content).arrange(content);
    }

    /**
     * Считает баллы за ответ.
     *
     * @param answer ответ студента, {@code null} — ответа нет, за него 0 баллов
     */
    public float grade(QuestionContent content, AnswerContent answer, int maxPoints) {
        QuestionTypeHandler<QuestionContent, AnswerContent> handler = handler(content);
        if (!handler.answerClass().isInstance(answer)) {
            return 0f;
        }
        return handler.grade(content, answer, maxPoints);
    }

    // Обработчик найден по виду самого содержимого, поэтому типы совпадают.
    @SuppressWarnings("unchecked")
    private QuestionTypeHandler<QuestionContent, AnswerContent> handler(QuestionContent content) {
        return (QuestionTypeHandler<QuestionContent, AnswerContent>) handlers.get(content.type());
    }
}
