package com.project.dto.course.tests;

import lombok.Data;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
     * Выбранные варианты (SINGLE, MULTIPLE) или все элементы в порядке студента (ORDERING).
     */
    private List<String> selectedOptionIds = new ArrayList<>();

    /**
     * Ответ, введённый текстом, числом или как true / false.
     */
    private String textAnswer;

    /**
     * Составленные пары (для MATCHING): id элемента → id варианта.
     */
    private Map<String, String> pairs = new HashMap<>();

    /**
     * Заполненные пропуски по порядку (для GAP_FILL).
     */
    private List<String> gaps = new ArrayList<>();
}
