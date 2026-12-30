package com.project.dto.api;

import java.time.Instant;

/**
 * Выданный токен. Передаётся в заголовке {@code Authorization: Bearer}.
 *
 * @param expiresAt когда токен перестанет действовать, если запросов не будет; каждый запрос отодвигает срок
 */
public record TokenDto(String token, Instant expiresAt) {

    /**
     * Токен равноценен паролю, в лог его писать нельзя.
     */
    @Override
    public String toString() {
        return "TokenDto[expiresAt=" + expiresAt + "]";
    }
}
