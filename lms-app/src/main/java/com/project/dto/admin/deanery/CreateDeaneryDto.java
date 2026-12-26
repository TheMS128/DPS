package com.project.dto.admin.deanery;

import com.project.dto.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.ToString;

/**
 * DTO для создания учетной записи сотрудника деканата.
 * <p>
 * Назначает пользователю права на просмотр отчетности и
 * управление ведомостями всех предметов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class CreateDeaneryDto {

    /**
     * ФИО сотрудника деканата или учебной части.
     */
    @NotBlank(message = "ФИО обязательно")
    private String fullName;

    /**
     * Рабочий Email адрес сотрудника.
     */
    @NotBlank(message = "Email обязателен")
    @Email(message = "Некорректный формат Email")
    private String email;

    /**
     * Системный пароль для входа в панель деканата.
     */
    @NotBlank(message = "Пароль обязателен")
    @StrongPassword
    @ToString.Exclude
    private String password;

    /**
     * Информация о должности или отделе сотрудника.
     */
    private String description;
}
