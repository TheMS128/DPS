package com.project.dto.admin.student;

import com.project.dto.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * DTO для корректировки данных в профиле студента.
 * <p>
 * Позволяет изменять личную информацию, сбрасывать пароль
 * и переводить студента в другую учебную группу.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EditStudentDto {

    /**
     * Уникальный идентификатор студента (UUID).
     */
    private String id;

    /**
     * Полное имя (ФИО) обучающегося.
     */
    @NotBlank(message = "ФИО обязательно")
    private String fullName;

    /**
     * Актуальный адрес электронной почты студента.
     */
    @NotBlank(message = "Email обязателен")
    @Email(message = "Некорректный формат Email")
    private String email;

    /**
     * Новый пароль (заполняется только при смене пароля администратором).
     */
    @StrongPassword
    @ToString.Exclude
    private String password;

    /**
     * Дополнительная информация о студенте.
     */
    private String description;

    /**
     * Идентификатор академической группы, в которой числится студент.
     */
    private Long groupId;
}
