package com.project.aireview.queue;

import com.project.aireview.model.LanguageModel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Настоящие обрывы связи с базой: сервис узнаёт их, не зависает и дальше работает на новом соединении.
 */
@SpringBootTest(properties = "spring.datasource.hikari.data-source-properties.socketTimeout=3")
@ActiveProfiles("test")
class LostConnectionTest {

    @Autowired
    private JdbcClient jdbc;

    @MockitoBean
    private LanguageModel model;

    @Test
    void silentDatabaseDoesNotHangService() {
        assertTimeoutPreemptively(Duration.ofSeconds(15), () -> assertLost("SELECT pg_sleep(20)"));
    }

    @Test
    void closedConnectionIsReplaced() {
        assertLost("SELECT pg_terminate_backend(pg_backend_pid())");
    }

    private void assertLost(String query) {
        assertThatThrownBy(() -> jdbc.sql(query).query().listOfRows())
                .isInstanceOfSatisfying(RuntimeException.class, e -> assertThat(ReviewWorker.isConnectionLost(e)).isTrue());
        assertThat(jdbc.sql("SELECT 1").query(Integer.class).single()).isEqualTo(1);
    }
}
