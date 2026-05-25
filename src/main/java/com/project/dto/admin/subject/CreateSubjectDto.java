package com.project.dto.admin.subject;

import com.project.models.Group;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.SubjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для создания новой учебной дисциплины.
 * <p>
 * Обеспечивает передачу базовых параметров курса и списков
 * для связи с преподавателями и студенческими группами.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class CreateSubjectDto {

    /**
     * Полное название учебного предмета.
     */
    @NotBlank(message = "Название предмета обязательно")
    private String title;

    /**
     * Аннотация или краткое описание курса.
     */
    private String description;

    /**
     * Категория дисциплины (Лекционная, Практика и т.д.).
     */
    @NotNull(message = "Тип дисциплины обязателен")
    private SubjectType subjectType = SubjectType.STANDARD;

    /**
     * Способ итоговой оценки (Зачет, Экзамен).
     */
    @NotNull(message = "Тип аттестации обязателен")
    private AssessmentType assessmentType = AssessmentType.EXAM;

    /**
     * Список выбранных ID преподавателей для ведения курса.
     */
    private List<String> selectedTeacherIds = new ArrayList<>();

    /**
     * Вспомогательный список всех преподавателей для выбора в интерфейсе.
     */
    private List<User> availableTeachers = new ArrayList<>();

    /**
     * Список ID групп, которым будет открыт доступ к материалам.
     */
    private List<Long> selectedGroupIds = new ArrayList<>();

    /**
     * Вспомогательный список всех групп для выбора в интерфейсе.
     */
    private List<Group> availableGroups = new ArrayList<>();
}
