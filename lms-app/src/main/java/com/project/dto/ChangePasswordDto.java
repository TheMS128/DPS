package com.project.dto;

import com.project.dto.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.ToString;

/**
 * Форма смены своего пароля.
 */
@Data
public class ChangePasswordDto {

    @NotBlank(message = "Введите текущий пароль")
    @ToString.Exclude
    private String currentPassword;

    @NotBlank(message = "Введите новый пароль")
    @StrongPassword
    @ToString.Exclude
    private String newPassword;

    @ToString.Exclude
    private String confirmation;
}
