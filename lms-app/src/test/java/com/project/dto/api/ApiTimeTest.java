package com.project.dto.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.TimeZone;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Перевод времени сервера в момент, одинаковый для клиентов в любом поясе.
 */
class ApiTimeTest {

    private final TimeZone original = TimeZone.getDefault();

    @BeforeEach
    void useMoscowTime() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Moscow"));
    }

    @AfterEach
    void restoreTimeZone() {
        TimeZone.setDefault(original);
    }

    @Test
    void localTimeIsReadInServerZone() {
        assertThat(ApiTime.toInstant(LocalDateTime.of(2027, 1, 25, 18, 0))).isEqualTo(Instant.parse("2027-01-25T15:00:00Z"));
    }

    @Test
    void missingTimeStaysMissing() {
        assertThat(ApiTime.toInstant(null)).isNull();
    }
}
