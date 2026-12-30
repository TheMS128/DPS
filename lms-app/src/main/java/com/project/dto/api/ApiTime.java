package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Время для API. В базе оно хранится по часам сервера без часового пояса, а клиент может быть в другом поясе,
 * поэтому наружу уходит момент времени.
 */
public final class ApiTime {

    private ApiTime() {
    }

    /**
     * Пояс берётся тот же, по которому работает {@link LocalDateTime#now()}.
     */
    public static @Nullable Instant toInstant(@Nullable LocalDateTime time) {
        return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant();
    }

    /**
     * Обратное преобразование: момент из запроса по часам сервера.
     */
    public static @Nullable LocalDateTime toLocal(@Nullable Instant time) {
        return time == null ? null : LocalDateTime.ofInstant(time, ZoneId.systemDefault());
    }
}
