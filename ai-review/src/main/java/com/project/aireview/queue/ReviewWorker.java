package com.project.aireview.queue;

import com.project.aireview.ReviewFailedException;
import com.project.aireview.ServiceUnavailableException;
import com.project.aireview.draft.DraftService;
import com.project.aireview.model.ModelProperties;
import com.project.review.ReviewDraft;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.NonTransientDataAccessResourceException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Выполняет задания по одному: локальная модель занимает всю память и двух работ сразу не проверит.
 */
@Slf4j
@Component
public class ReviewWorker {

    private static final int MAX_ATTEMPTS = 3;
    private static final String INTERNAL_ERROR = "Внутренняя ошибка сервиса проверки.";
    private static final Duration UNAVAILABLE_DELAY = Duration.ofMinutes(1);
    private static final Duration LEASE_RESERVE = Duration.ofMinutes(5);
    /** Дольше ждать базу не стоит: задание всё равно останется в очереди и будет выполнено заново. */
    private static final Duration SAVE_LIMIT = Duration.ofHours(1);

    private final ReviewQueue queue;
    private final DraftService drafts;
    private final ModelProperties model;
    private final Duration saveRetryInterval;

    public ReviewWorker(ReviewQueue queue,
                        DraftService drafts,
                        ModelProperties model,
                        @Value("${ai-review.queue.save-retry-interval}") Duration saveRetryInterval) {
        this.queue = queue;
        this.drafts = drafts;
        this.model = model;
        this.saveRetryInterval = saveRetryInterval;
    }

    @Scheduled(fixedDelayString = "${ai-review.queue.poll-interval}")
    public void processWaiting() {
        while (!Thread.currentThread().isInterrupted() && processNext()) {
            log.debug("Looking for the next job");
        }
    }

    /**
     * @return {@code false}, если готовых заданий нет или сейчас их не выполнить
     */
    boolean processNext() {
        // На черновик уходит два обращения к модели.
        Optional<ClaimedJob> claimed = queue.claim(model.timeout().multipliedBy(2).plus(LEASE_RESERVE));
        if (claimed.isEmpty()) {
            return false;
        }
        ClaimedJob job = claimed.get();
        if (job.attempt() > MAX_ATTEMPTS) {
            // Сюда попадает работа, на которой сервис падает, не успев записать ошибку.
            fail(job, "Проверка несколько раз прерывалась.");
            return true;
        }
        log.info("Job {} started, attempt {}", job.id(), job.attempt());
        ReviewDraft draft;
        try {
            draft = drafts.prepare(job.task());
        } catch (ServiceUnavailableException e) {
            log.warn("Job {} postponed: {}", job.id(), e.getMessage(), e);
            postpone(job, e.getMessage(), UNAVAILABLE_DELAY, false);
            return false;
        } catch (ReviewFailedException e) {
            log.warn("Job {} failed: {}", job.id(), e.getMessage());
            retryOrFail(job, e.getMessage(), e.isPermanent());
            return true;
        } catch (RuntimeException e) {
            log.error("Job {} failed unexpectedly", job.id(), e);
            retryOrFail(job, INTERNAL_ERROR, false);
            return true;
        }
        save(job, draft);
        return true;
    }

    private void save(ClaimedJob job, ReviewDraft draft) {
        try {
            boolean saved = whenConnected(job, () -> queue.complete(job, draft));
            log.info("Job {} finished in {} s, saved: {}", job.id(), draft.origin().seconds(), saved);
        } catch (RuntimeException e) {
            if (isConnectionLost(e)) {
                throw e;
            }
            log.error("Draft of job {} cannot be saved", job.id(), e);
            retryOrFail(job, INTERNAL_ERROR, false);
        }
    }

    private void retryOrFail(ClaimedJob job, String reason, boolean permanent) {
        if (permanent || job.attempt() >= MAX_ATTEMPTS) {
            fail(job, reason);
        } else {
            postpone(job, reason, Duration.ofMinutes(job.attempt()), true);
        }
    }

    private void fail(ClaimedJob job, String reason) {
        whenConnected(job, () -> {
            queue.fail(job, reason);
            return true;
        });
    }

    private void postpone(ClaimedJob job, String reason, Duration delay, boolean countAttempt) {
        whenConnected(job, () -> {
            queue.postpone(job, reason, delay, countAttempt);
            return true;
        });
    }

    /**
     * Записывает итог задания, а при обрыве связи с базой повторяет запись: черновик готовился несколько минут, и терять его нельзя.
     * Повтор безопасен: очередь примет итог, только если задание всё ещё наше и не закрыто.
     */
    private boolean whenConnected(ClaimedJob job, Supplier<Boolean> write) {
        long started = System.nanoTime();
        while (true) {
            try {
                return write.get();
            } catch (RuntimeException e) {
                if (!isConnectionLost(e) || System.nanoTime() - started > SAVE_LIMIT.toNanos()) {
                    throw e;
                }
                log.warn("Database is unavailable, result of job {} will be saved later: {}", job.id(), e.getMessage());
                try {
                    Thread.sleep(saveRetryInterval);
                } catch (InterruptedException _) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    static boolean isConnectionLost(RuntimeException e) {
        return e instanceof TransactionException || e instanceof NonTransientDataAccessResourceException
                || e instanceof TransientDataAccessException || e instanceof RecoverableDataAccessException;
    }
}
