package com.project.dto.api;

import com.project.models.enums.Role;

/**
 * Текущий пользователь и CSRF-токен, без которого интерфейс не сможет ничего изменить.
 */
public record SessionDto(String email, String fullName, Role role, CsrfDto csrf) {

    /**
     * Токен отправляется в заголовке запроса, а в обычной форме — параметром.
     */
    public record CsrfDto(String headerName, String parameterName, String token) {
    }
}
