package com.project.dto.admin.teacher;

import com.project.dto.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.ToString;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для первичной регистрации преподавателя в системе.
 * <p>
 * Содержит учетные данные и начальный список идентификаторов
 * учебных дисциплин для закрепления за пользователем.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class CreateTeacherDto {

    /**
     * Полное имя (ФИО) преподавателя.
     */
    @NotBlank(message = "ФИО обязательно")
    private String fullName;

    /**
     * Электронная почта, используемая как логин для входа.
     */
    @NotBlank(message = "Email обязателен")
    @Email(message = "Некорректный формат Email")
    private String email;

    /**
     * Временный или постоянный пароль для доступа к аккаунту.
     */
    @NotBlank(message = "Пароль обязателен")
    @StrongPassword
    @ToString.Exclude
    private String password;

    /**
     * Краткая информация (должность, кафедра, ученая степень).
     */
    private String description;

    /**
     * Список идентификаторов предметов, назначаемых преподавателю.
     */
    private List<Long> selectedSubjectIds = new ArrayList<>();
}
