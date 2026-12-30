package com.project.aireview;

import com.project.aireview.model.LanguageModel;
import com.project.aireview.queue.ReviewQueue;
import com.project.aireview.queue.ClaimedJob;
import com.project.review.ReviewDraft;
import com.project.review.ReviewTask;
import com.project.review.ReviewTask.Requirement;
import com.project.review.ReviewTask.TaskFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Очередь на настоящей базе. Все запросы сервиса идут от его роли, поэтому тест проверяет и выданные ей права.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReviewQueueTest {

    /** Код PostgreSQL «insufficient_privilege». */
    private static final String NO_RIGHTS = "42501";

    private static final Duration LEASE = Duration.ofMinutes(10);
    private static final ReviewTask TASK = new ReviewTask("Поиск", "Напишите поиск", List.of(new Requirement("R1", "Работает", 3)),
            List.of(new TaskFile("labs/submissions/a.docx", "отчёт.docx")));
    private static final ReviewDraft DRAFT = new ReviewDraft(0.5, "Итог", List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), new ReviewDraft.Origin("m", "d", "1", 1, 2, 3));

    @Autowired
    private ReviewQueue queue;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private JsonMapper json;

    @MockitoBean
    private LanguageModel model;

    private long jobId;

    @BeforeEach
    void enqueue() {
        jdbc.sql("DELETE FROM queue.review_job").update();
        long subject = insert("INSERT INTO subjects (title, subject_type, assessment_type, status) "
                + "VALUES ('Сети', 'STANDARD', 'EXAM', 'PUBLISHED') RETURNING id");
        long lab = insert("INSERT INTO lab_works (title, max_score, is_mandatory, allow_changes_after_grading, status, subject_id) "
                + "VALUES ('Поиск', 10, true, false, 'PUBLISHED', " + subject + ") RETURNING id");
        jdbc.sql("INSERT INTO users (id, email, password, full_name, role) "
                + "VALUES ('queue-test', 'queue@test.com', '-', 'Студент', 'ROLE_STUDENT')").update();
        long submission = insert("INSERT INTO lab_submissions (lab_work_id, student_id) VALUES (" + lab + ", 'queue-test') RETURNING id");
        long version = insert("INSERT INTO lab_submission_versions (submission_id, number, submission_time, is_late) "
                + "VALUES (" + submission + ", 1, now(), false) RETURNING id");
        jobId = jdbc.sql("INSERT INTO queue.review_job (version_id, kind, dedup_key, payload) "
                        + "VALUES (:version, 'DRAFT', 'key', CAST(:payload AS jsonb)) RETURNING id")
                .param("version", version).param("payload", json.writeValueAsString(TASK)).query(Long.class).single();
        jdbc.sql("SET LOCAL ROLE lms_ai_review").update();
    }

    @Test
    void draftIsSavedOnce() {
        ClaimedJob job = queue.claim(LEASE).orElseThrow();
        assertThat(job.id()).isEqualTo(jobId);
        assertThat(job.task()).isEqualTo(TASK);
        assertThat(queue.claim(LEASE)).as("Взятое задание второй раз не выдаётся").isEmpty();

        assertThat(queue.complete(job, DRAFT)).isTrue();
        assertThat(queue.complete(job, DRAFT)).isFalse();

        assertThat(json.readValue(jdbc.sql("SELECT result FROM queue.review_result WHERE job_id = :id").param("id", jobId)
                .query(String.class).single(), ReviewDraft.class)).isEqualTo(DRAFT);
        assertThat(job()).containsEntry("status", "DONE");
    }

    @Test
    void expiredLeaseGivesJobToAnother() {
        ClaimedJob stale = queue.claim(Duration.ZERO).orElseThrow();

        ClaimedJob current = queue.claim(LEASE).orElseThrow();

        assertThat(current.attempt()).isEqualTo(2);
        assertThat(queue.complete(stale, DRAFT)).as("Опоздавший результат не нужен").isFalse();
        queue.fail(stale, "Поздно");
        assertThat(queue.complete(current, DRAFT)).isTrue();
    }

    @Test
    void postponedJobWaits() {
        queue.postpone(queue.claim(LEASE).orElseThrow(), "Модель недоступна", Duration.ofMinutes(1), false);

        assertThat(queue.claim(LEASE)).isEmpty();
        assertThat(job()).containsEntry("status", "PENDING").containsEntry("attempts", 0).containsEntry("last_error", "Модель недоступна");
    }

    @Test
    void roleSeesOnlyQueue() {
        for (String query : List.of("SELECT count(*) FROM users", "SELECT count(*) FROM lab_submission_versions",
                "DELETE FROM queue.review_job", "UPDATE queue.review_job SET payload = '{}'")) {
            jdbc.sql("SAVEPOINT before_query").update();
            assertThatThrownBy(() -> jdbc.sql(query).query().listOfRows()).as(query).rootCause()
                    .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(NO_RIGHTS));
            jdbc.sql("ROLLBACK TO SAVEPOINT before_query").update();
        }
    }

    private Map<String, Object> job() {
        return jdbc.sql("SELECT * FROM queue.review_job WHERE id = :id").param("id", jobId).query().singleRow();
    }

    private long insert(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
