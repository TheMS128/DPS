package com.project.models.question;

import java.util.UUID;

/**
 * Элемент вопроса: левая или правая часть соответствия, шаг последовательности.
 *
 * @param id   идентификатор внутри вопроса; случайный, чтобы не подсказывать студенту ответ
 * @param text текст элемента
 */
public record TextItem(String id, String text) {

    /**
     * Создаёт элемент с новым идентификатором.
     */
    public static TextItem of(String text) {
        return new TextItem(UUID.randomUUID().toString(), text);
    }
}
