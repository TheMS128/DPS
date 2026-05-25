package com.project.dto.course.tests;

import lombok.Data;
import java.time.LocalDateTime;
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
     * Лимит времени на выполнение в минутах.
     */
    private int timeLimitMinutes;

    /**
     * Фактическое время начала попытки на сервере.
     */
    private LocalDateTime startTime;

    /**
     * Набор вопросов, включенных в данную попытку.
     */
    private List<QuestionTakeDto> questions = new ArrayList<>();
}
