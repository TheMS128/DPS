package com.project.dto.admin.student;

import com.project.dto.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.ToString;

/**
 * DTO для внесения нового студента в базу данных системы.
 * <p>
 * Содержит минимально необходимый набор данных для создания
 * учетной записи и привязки к образовательному процессу.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class CreateStudentDto {

    /**
     * Идентификатор (обычно генерируется автоматически, если не передан).
     */
    private String id;

    /**
     * Полное имя (ФИО) нового студента.
     */
    @NotBlank(message = "ФИО обязательно")
    private String fullName;

    /**
     * Email адрес для активации аккаунта и входа.
     */
    @NotBlank(message = "Email обязателен")
    @Email(message = "Некорректный формат Email")
    private String email;

    /**
     * Первичный пароль для доступа в систему.
     */
    @NotBlank(message = "Пароль обязателен")
    @StrongPassword
    @ToString.Exclude
    private String password;

    /**
     * Краткое описание или заметки по студенту.
     */
    private String description;

    /**
     * Идентификатор группы, в которую зачисляется студент.
     */
    private Long groupId;
}
