package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.AnswerContent;
import com.project.models.question.QuestionContent;

import java.util.List;

/**
 * Правила одного вида вопросов: корректность содержимого, подготовка к показу и подсчёт баллов.
 *
 * @param <C> содержимое вопроса
 * @param <A> ответ студента
 */
public interface QuestionTypeHandler<C extends QuestionContent, A extends AnswerContent> {

    QuestionType type();

    Class<A> answerClass();

    /**
     * Проверяет содержимое, заданное преподавателем.
     *
     * @return сообщения об ошибках, пустой список — вопрос корректен
     */
    List<String> validate(C content);

    /**
     * Готовит содержимое для попытки, например перемешивает варианты.
     */
    default C arrange(C content) {
        return content;
    }

    /**
     * Считает баллы за ответ, от 0 до {@code maxPoints}.
     */
    float grade(C content, A answer, int maxPoints);
}
