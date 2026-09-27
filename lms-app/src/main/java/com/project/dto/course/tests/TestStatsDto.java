package com.project.dto.course.tests;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для отображения сводной статистики по конкретному тесту.
 * <p>
 * Агрегирует информацию о тесте, предмете и результатах всех
 * студентов, имеющих доступ к курсу.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class TestStatsDto {

    /**
     * Идентификатор теста.
     */
    private Long testId;

    /**
     * Идентификатор предмета.
     */
    private Long subjectId;

    /**
     * Заголовок теста.
     */
    private String testTitle;

    /**
     * Название дисциплины.
     */
    private String subjectTitle;

    /**
     * Список индивидуальных результатов студентов.
     */
    private List<StudentResultDto> results = new ArrayList<>();
}
