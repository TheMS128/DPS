package com.project.aireview.queue;

import com.project.aireview.ReviewFailedException;
import com.project.aireview.ServiceUnavailableException;
import com.project.aireview.draft.DraftService;
import com.project.aireview.model.ModelProperties;
import com.project.review.ReviewDraft;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Выполняет задания по одному: локальная модель занимает всю память и двух работ сразу не проверит.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewWorker {

    private static final int MAX_ATTEMPTS = 3;
    private static final Duration UNAVAILABLE_DELAY = Duration.ofMinutes(1);
    private static final Duration LEASE_RESERVE = Duration.ofMinutes(5);

    private final ReviewQueue queue;
    private final DraftService drafts;
    private final ModelProperties model;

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
            queue.fail(job, "Проверка несколько раз прерывалась.");
            return true;
        }
        log.info("Job {} started, attempt {}", job.id(), job.attempt());
        try {
            ReviewDraft draft = drafts.prepare(job.task());
            boolean saved = queue.complete(job, draft);
            log.info("Job {} finished in {} s, saved: {}", job.id(), draft.origin().seconds(), saved);
        } catch (ServiceUnavailableException e) {
            log.warn("Job {} postponed: {}", job.id(), e.getMessage(), e);
            queue.postpone(job, e.getMessage(), UNAVAILABLE_DELAY, false);
            return false;
        } catch (ReviewFailedException e) {
            log.warn("Job {} failed: {}", job.id(), e.getMessage());
            retryOrFail(job, e.getMessage(), e.isPermanent());
        } catch (RuntimeException e) {
            log.error("Job {} failed unexpectedly", job.id(), e);
            retryOrFail(job, "Внутренняя ошибка сервиса проверки.", false);
        }
        return true;
    }

    private void retryOrFail(ClaimedJob job, String reason, boolean permanent) {
        if (permanent || job.attempt() >= MAX_ATTEMPTS) {
            queue.fail(job, reason);
        } else {
            queue.postpone(job, reason, Duration.ofMinutes(job.attempt()), true);
        }
    }
}
