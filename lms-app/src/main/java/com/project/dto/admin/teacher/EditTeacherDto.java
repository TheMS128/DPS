package com.project.dto.admin.teacher;

import com.project.dto.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для редактирования существующего профиля преподавателя.
 * <p>
 * Позволяет обновлять персональные данные и корректировать
 * список закрепленных за лектором дисциплин.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EditTeacherDto {

    /**
     * Уникальный идентификатор пользователя (UUID).
     */
    private String id;

    /**
     * Обновленное ФИО преподавателя.
     */
    @NotBlank(message = "ФИО обязательно")
    private String fullName;

    /**
     * Новый контактный Email преподавателя.
     */
    @NotBlank(message = "Email обязателен")
    @Email(message = "Некорректный формат Email")
    private String email;

    /**
     * Новый пароль (заполняется только при необходимости смены).
     */
    @StrongPassword
    @ToString.Exclude
    private String password;

    /**
     * Обновленное описание профиля.
     */
    private String description;

    /**
     * Актуальный список идентификаторов назначенных предметов.
     */
    @Builder.Default
    private List<Long> selectedSubjectIds = new ArrayList<>();
}
