package com.project.dto.admin.group;

import com.project.models.User;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для изменения атрибутов и состава академической группы.
 * <p>
 * Позволяет переименовать группу и полностью обновить список
 * участников.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EditGroupDto {

    /**
     * Идентификатор редактируемой группы.
     */
    private Long id;

    /**
     * Новое название учебной группы.
     */
    @NotBlank(message = "Название группы обязательно")
    private String groupName;

    /**
     * Список ID студентов, входящих в обновленный состав группы.
     */
    private List<String> selectedStudentIds = new ArrayList<>();

    /**
     * Полный список студентов системы для управления членством.
     */
    private List<User> availableStudents = new ArrayList<>();
}
