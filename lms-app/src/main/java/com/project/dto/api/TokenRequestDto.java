package com.project.dto.api;

import jakarta.validation.constraints.NotBlank;

/**
 * Данные для входа мобильного приложения.
 */
public record TokenRequestDto(@NotBlank String email, @NotBlank String password) {

    /**
     * Подробный лог Spring MVC печатает тело запроса, пароль туда попасть не должен.
     */
    @Override
    public String toString() {
        return "TokenRequestDto[email=" + email + "]";
    }
}
