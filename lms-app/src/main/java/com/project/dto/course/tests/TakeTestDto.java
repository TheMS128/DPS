package com.project.dto.course.tests;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * Сводный DTO для инициализации сессии прохождения теста.
 * <p>
 * Содержит метаданные теста, параметры ограничения времени и
 * список вопросов, отобранных для данной попытки.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class TakeTestDto {

    /**
     * Идентификатор теста.
     */
    private Long testId;

    /**
     * Идентификатор созданной сессии прохождения.
     */
    private Long testAttemptId;

    /**
     * Название теста.
     */
    private String title;

    /**
     * Сколько секунд осталось до конца попытки; null, если лимита времени нет.
     */
    private Long secondsLeft;

    /**
     * Набор вопросов, включенных в данную попытку.
     */
    private List<QuestionTakeDto> questions = new ArrayList<>();
}
