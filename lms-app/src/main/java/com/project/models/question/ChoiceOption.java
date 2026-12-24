package com.project.models.question;

import java.util.UUID;

/**
 * Вариант ответа.
 *
 * @param id      идентификатор внутри вопроса; случайный, чтобы не подсказывать студенту порядок
 * @param text    текст варианта
 * @param correct верный ли вариант
 */
public record ChoiceOption(String id, String text, boolean correct) {

    /**
     * Создаёт вариант с новым идентификатором.
     */
    public static ChoiceOption of(String text, boolean correct) {
        return new ChoiceOption(UUID.randomUUID().toString(), text, correct);
    }
}
