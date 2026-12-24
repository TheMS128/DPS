package com.project.dto.course.tests;

import com.project.models.TestAttempt;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO для передачи стартовой информации о тесте во View.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StartTestDto {

    /**
     * Сущность теста.
     */
    private com.project.models.Test test;

    /**
     * Количество использованных попыток.
     */
    private int attemptsUsed;

    /**
     * Флаг разрешения на прохождение теста.
     */
    private boolean canTake;

    /**
     * Флаг наличия незавершенной попытки.
     */
    private boolean hasActiveAttempt;

    /**
     * Список завершенных попыток.
     */
    private List<TestAttempt> pastAttempts;
}
