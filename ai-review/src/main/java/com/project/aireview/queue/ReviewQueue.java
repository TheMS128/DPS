package com.project.aireview.queue;

import com.project.review.ReviewDraft;
import com.project.review.ReviewTask;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Очередь заданий в схеме {@code queue}.
 * <p>
 * Задание берётся короткой транзакцией и закрепляется на срок: пока работает модель, соединение с базой не занято.
 * Если сервис упал, по истечении срока задание возьмут снова. Завершение проверяет, что задание всё ещё наше.
 */
@Repository
@RequiredArgsConstructor
public class ReviewQueue {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    /**
     * Берёт самое раннее из готовых заданий.
     */
    @Transactional
    public Optional<ClaimedJob> claim(Duration lease) {
        return jdbc.sql("""
                        UPDATE queue.review_job
                        SET status = 'RUNNING', attempts = attempts + 1, lease_until = clock_timestamp() + make_interval(secs => :lease)
                        WHERE id = (SELECT id FROM queue.review_job
                                    WHERE status = 'PENDING' AND run_after <= clock_timestamp()
                                       OR status = 'RUNNING' AND lease_until < clock_timestamp()
                                    ORDER BY id
                                    LIMIT 1
                                    FOR UPDATE SKIP LOCKED)
                        RETURNING id, payload, attempts, lease_until""")
                .param("lease", lease.toSeconds())
                .query((row, _) -> new ClaimedJob(row.getLong("id"),
                        json.readValue(row.getString("payload"), ReviewTask.class),
                        row.getInt("attempts"),
                        row.getObject("lease_until", OffsetDateTime.class)))
                .optional();
    }

    /**
     * Сохраняет черновик и закрывает задание.
     *
     * @return {@code false}, если задание уже не наше: удалено, заменено или взято заново; черновик тогда не нужен
     */
    @Transactional
    public boolean complete(ClaimedJob job, ReviewDraft draft) {
        if (!finish(job, "DONE", null)) {
            return false;
        }
        jdbc.sql("INSERT INTO queue.review_result (job_id, result) VALUES (:id, CAST(:result AS jsonb))")
                .param("id", job.id())
                .param("result", json.writeValueAsString(draft))
                .update();
        return true;
    }

    /**
     * Закрывает задание, которое выполнить не удалось.
     */
    @Transactional
    public void fail(ClaimedJob job, String reason) {
        finish(job, "DEAD", reason);
    }

    /**
     * Возвращает задание в очередь.
     *
     * @param countAttempt засчитать ли попытку
     */
    @Transactional
    public void postpone(ClaimedJob job, String reason, Duration delay, boolean countAttempt) {
        jdbc.sql("""
                        UPDATE queue.review_job
                        SET status = 'PENDING', attempts = :attempts, last_error = :reason, lease_until = NULL,
                            run_after = clock_timestamp() + make_interval(secs => :delay)
                        WHERE id = :id AND status = 'RUNNING' AND lease_until = :lease""")
                .param("attempts", countAttempt ? job.attempt() : job.attempt() - 1)
                .param("reason", reason)
                .param("delay", delay.toSeconds())
                .param("id", job.id())
                .param("lease", job.leaseUntil())
                .update();
    }

    private boolean finish(ClaimedJob job, String status, String reason) {
        return jdbc.sql("""
                        UPDATE queue.review_job
                        SET status = :status, last_error = :reason, lease_until = NULL, finished_at = clock_timestamp()
                        WHERE id = :id AND status = 'RUNNING' AND lease_until = :lease""")
                .param("status", status)
                .param("reason", reason)
                .param("id", job.id())
                .param("lease", job.leaseUntil())
                .update() == 1;
    }
}
