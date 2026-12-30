package com.project.dto.api;

import com.project.models.enums.Role;
import org.jspecify.annotations.Nullable;

/**
 * Текущий пользователь.
 *
 * @param group учебная группа, есть только у студента
 * @param csrf  без него веб-интерфейс не сможет ничего изменить; при входе по токену не нужен и не передаётся
 */
public record SessionDto(String email, String fullName, Role role, @Nullable String group, @Nullable CsrfDto csrf) {

    /**
     * Токен отправляется в заголовке запроса, а в обычной форме — параметром.
     */
    public record CsrfDto(String headerName, String parameterName, String token) {
    }
}
