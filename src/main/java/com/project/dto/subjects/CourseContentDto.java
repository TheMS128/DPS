package com.project.dto.subjects;

import com.project.models.Group;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.SubjectType;
import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * Сводный DTO для отображения панели управления контентом предмета.
 * <p>
 * Агрегирует статистические данные о количестве учебных материалов
 * и текущие настройки публикации курса.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class CourseContentDto {

    /**
     * Идентификатор предмета.
     */
    private Long id;

    /**
     * Полное название учебной дисциплины.
     */
    private String title;

    /**
     * Текущий статус видимости (HIDDEN/PUBLISHED).
     */
    private ContentStatus status;

    /**
     * Категория дисциплины (Стандартная, Практика и т.д.).
     */
    private SubjectType subjectType;

    /**
     * Тип итогового контроля (Зачет, Экзамен).
     */
    private AssessmentType assessmentType;

    /**
     * Общее количество загруженных лекций.
     */
    private int lecturesCount;

    /**
     * Общее количество созданных тестов.
     */
    private int testsCount;

    /**
     * Общее количество лабораторных работ.
     */
    private int labsCount;

    /**
     * Список всех доступных групп для настройки доступа.
     */
    private List<Group> allGroups = new ArrayList<>();

    /**
     * Идентификаторы групп, привязанных к данному курсу.
     */
    private List<Long> selectedGroupIds = new ArrayList<>();
}
