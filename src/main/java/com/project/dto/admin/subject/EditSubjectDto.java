package com.project.dto.admin.subject;

import com.project.models.Group;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.SubjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для внесения изменений в настройки существующего предмета.
 * <p>
 * Включает возможность управления статусом публикации курса
 * и составом участников (преподавателей и групп).
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EditSubjectDto {

    /**
     * Идентификатор редактируемого предмета.
     */
    private Long id;

    /**
     * Актуальное название дисциплины.
     */
    @NotBlank(message = "Название предмета обязательно")
    private String title;

    /**
     * Описание или требования к курсу.
     */
    private String description;

    /**
     * Текущий статус публикации (Скрыт/Опубликован).
     */
    private ContentStatus status;

    /**
     * Установленный тип дисциплины.
     */
    @NotNull(message = "Тип дисциплины обязателен")
    private SubjectType subjectType;

    /**
     * Установленный тип аттестации.
     */
    @NotNull(message = "Тип аттестации обязателен")
    private AssessmentType assessmentType;

    /**
     * Идентификаторы назначенных на курс преподавателей.
     */
    private List<String> selectedTeacherIds = new ArrayList<>();

    /**
     * Полный список преподавателей системы для редактирования.
     */
    private List<User> availableTeachers = new ArrayList<>();

    /**
     * Идентификаторы групп, обучающихся по данному предмету.
     */
    private List<Long> selectedGroupIds = new ArrayList<>();

    /**
     * Полный список групп системы для редактирования.
     */
    private List<Group> availableGroups = new ArrayList<>();
}
