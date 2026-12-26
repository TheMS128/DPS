package com.project.dto.admin.deanery;

import com.project.dto.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.ToString;

/**
 * DTO для обновления профиля действующего сотрудника деканата.
 * <p>
 * Позволяет актуализировать контактные данные и сведения о должности.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class EditDeaneryDto {

    /**
     * Уникальный идентификатор записи (UUID).
     */
    private String id;

    /**
     * Обновленное ФИО сотрудника.
     */
    @NotBlank(message = "ФИО обязательно")
    private String fullName;

    /**
     * Актуальный Email адрес сотрудника.
     */
    @NotBlank(message = "Email обязателен")
    @Email(message = "Некорректный формат Email")
    private String email;

    /**
     * Новый пароль (заполняется только при необходимости сброса).
     */
    @StrongPassword
    @ToString.Exclude
    private String password;

    /**
     * Обновленные сведения о сотруднике.
     */
    private String description;
}
