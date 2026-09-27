package com.project.dto.course.tests;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * DTO для управления вариантом ответа в конструкторе тестов.
 * <p>
 * Используется преподавателями для создания и редактирования
 * правильных и ложных вариантов ответов на вопросы.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class AnswerOptionDto {

    /**
     * Идентификатор варианта ответа.
     */
    private Long id;

    /**
     * Текстовое содержание варианта ответа.
     */
    @NotBlank(message = "Текст ответа обязателен")
    private String text;

    /**
     * Признак правильности данного варианта.
     */
    private boolean correct;
}
