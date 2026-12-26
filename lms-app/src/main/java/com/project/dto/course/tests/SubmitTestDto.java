package com.project.dto.course.tests;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для передачи ответов студента при завершении теста и при сохранении по ходу попытки.
 * <p>
 * При сохранении приходят только изменённые вопросы.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class SubmitTestDto {

    /**
     * Идентификатор текущей сессии (попытки) тестирования.
     */
    private Long testAttemptId;

    /**
     * Коллекция ответов пользователя по каждому вопросу.
     */
    private List<UserAnswerInputDto> answers = new ArrayList<>();
}
