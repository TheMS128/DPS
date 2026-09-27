package com.project.dto.admin.group;

import com.project.models.User;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для создания новой академической группы.
 * <p>
 * Используется для задания имени группы и формирования начального
 * состава студентов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class CreateGroupDto {

    /**
     * Официальное наименование учебной группы (код группы).
     */
    @NotBlank(message = "Название группы обязательно")
    private String groupName;

    /**
     * Список ID студентов, включаемых в группу при создании.
     */
    private List<String> selectedStudentIds = new ArrayList<>();

    /**
     * Вспомогательный список всех студентов без группы для выбора.
     */
    private List<User> availableStudents = new ArrayList<>();
}
