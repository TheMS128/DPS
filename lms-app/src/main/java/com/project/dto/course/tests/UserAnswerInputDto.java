package com.project.dto.course.tests;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO ввода ответа пользователя на конкретный вопрос.
 * <p>
 * Передает данные, введенные студентом (выбранные ID опций или текст),
 * для последующей валидации и оценки сервером.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class UserAnswerInputDto {

    /**
     * Идентификатор вопроса, на который дается ответ.
     */
    private Long answerId;

    /**
     * Список выбранных вариантов (для SINGLE и MULTIPLE типов).
     */
    private List<String> selectedOptionIds = new ArrayList<>();

    /**
     * Ответ, введённый текстом, числом или как true / false.
     */
    private String textAnswer;
}
