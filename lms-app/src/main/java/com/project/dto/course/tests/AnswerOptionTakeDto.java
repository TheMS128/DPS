package com.project.dto.course.tests;

import lombok.Data;

/**
 * Упрощенный DTO варианта ответа для процесса прохождения теста.
 * <p>
 * В отличие от {@link AnswerOptionDto}, не содержит информацию о правильности,
 * обеспечивая безопасность данных при передаче на сторону студента.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class AnswerOptionTakeDto {

    /**
     * Идентификатор варианта ответа.
     */
    private String id;

    /**
     * Текст варианта ответа для отображения пользователю.
     */
    private String text;
}
