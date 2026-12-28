package com.project.repositories;

import com.project.review.ReviewDraft;
import com.project.review.ReviewTask;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.util.DigestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;

/**
 * Очередь заданий для сервиса {@code ai-review}. Приложение ставит задания и читает готовые черновики, сервис — остальное.
 */
@Repository
@RequiredArgsConstructor
public class ReviewQueueRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    /**
     * Ставит задание, если такого же ещё нет. Прежнее задание по этой версии с другим содержимым заменяется вместе с черновиком.
     *
     * @return {@code true}, если задание поставлено
     */
    public boolean enqueue(Long versionId, ReviewTask task) {
        String payload = json.writeValueAsString(task);
        String key = DigestUtils.md5DigestAsHex(payload.getBytes(StandardCharsets.UTF_8));
        jdbc.sql("DELETE FROM queue.review_job WHERE version_id = :version AND dedup_key <> :key")
                .param("version", versionId).param("key", key).update();
        return jdbc.sql("""
                        INSERT INTO queue.review_job (version_id, kind, dedup_key, payload)
                        VALUES (:version, 'DRAFT', :key, CAST(:payload AS jsonb))
                        ON CONFLICT (version_id, kind) DO NOTHING""")
                .param("version", versionId).param("key", key).param("payload", payload).update() == 1;
    }

    public void delete(Long versionId) {
        jdbc.sql("DELETE FROM queue.review_job WHERE version_id = :version").param("version", versionId).update();
    }

    /**
     * Снимает невыполненные задания по прежним версиям решения: студент их уже заменил.
     */
    public void deleteUnfinishedBefore(Long submissionId, int number) {
        jdbc.sql("""
                        DELETE FROM queue.review_job
                        WHERE status <> 'DONE' AND version_id IN (SELECT id FROM lab_submission_versions
                                                                  WHERE submission_id = :submission AND number < :number)""")
                .param("submission", submissionId).param("number", number).update();
    }

    /**
     * Возвращает задания по версиям вместе с готовыми черновиками.
     */
    public List<ReviewJob> findByVersions(Collection<Long> versionIds) {
        if (versionIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                        SELECT version_id, status, last_error, result
                        FROM queue.review_job LEFT JOIN queue.review_result ON job_id = id
                        WHERE version_id IN (:versions)""")
                .param("versions", versionIds)
                .query((row, _) -> {
                    String result = row.getString("result");
                    return new ReviewJob(row.getLong("version_id"), row.getString("status"), row.getString("last_error"),
                            result == null ? null : json.readValue(result, ReviewDraft.class));
                })
                .list();
    }

    /**
     * Задание на черновик.
     *
     * @param status    {@code PENDING}, {@code RUNNING}, {@code DONE} или {@code DEAD}
     * @param lastError объяснение для преподавателя
     * @param draft     черновик; есть только у выполненного задания
     */
    public record ReviewJob(Long versionId, String status, @Nullable String lastError, @Nullable ReviewDraft draft) {
    }
}
