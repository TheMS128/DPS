package com.project.aireview.queue;

import com.project.aireview.ReviewFailedException;
import com.project.aireview.ServiceUnavailableException;
import com.project.aireview.draft.DraftService;
import com.project.aireview.model.ModelProperties;
import com.project.review.ReviewDraft;
import com.project.review.ReviewTask;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Что происходит с заданием после ошибки.
 */
class ReviewWorkerTest {

    private static final ReviewTask TASK = new ReviewTask("Поиск", "", List.of(), List.of());

    private final ReviewQueue queue = mock(ReviewQueue.class);
    private final DraftService drafts = mock(DraftService.class);
    private final ReviewWorker worker = new ReviewWorker(queue, drafts,
            new ModelProperties(URI.create("http://localhost"), "m", 1, 1, Duration.ofMinutes(20)));

    @Test
    void savesDraft() {
        ReviewDraft draft = new ReviewDraft(1.0, "", List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                new ReviewDraft.Origin("m", "d", "1", 0, 0, 0));
        ClaimedJob job = claimed(1);
        when(drafts.prepare(TASK)).thenReturn(draft);

        assertThat(worker.processNext()).isTrue();

        verify(queue).claim(Duration.ofMinutes(45));
        verify(queue).complete(job, draft);
    }

    @Test
    void unavailableModelDoesNotSpendAttempt() {
        ClaimedJob job = claimed(3);
        when(drafts.prepare(TASK)).thenThrow(new ServiceUnavailableException("Нет модели", null));

        assertThat(worker.processNext()).as("Остальные задания сейчас тоже не выполнить").isFalse();

        verify(queue).postpone(eq(job), eq("Нет модели"), any(), eq(false));
    }

    @Test
    void badAnswerIsRetriedThreeTimes() {
        when(drafts.prepare(TASK)).thenThrow(ReviewFailedException.retryable("Плохой ответ"));

        ClaimedJob second = claimed(2);
        worker.processNext();
        verify(queue).postpone(second, "Плохой ответ", Duration.ofMinutes(2), true);

        ClaimedJob third = claimed(3);
        worker.processNext();
        verify(queue).fail(third, "Плохой ответ");
    }

    @Test
    void unreadableWorkFailsAtOnce() {
        ClaimedJob job = claimed(1);
        when(drafts.prepare(TASK)).thenThrow(ReviewFailedException.permanent("Нечего читать"));

        worker.processNext();

        verify(queue).fail(job, "Нечего читать");
    }

    @Test
    void jobThatKillsServiceIsNotRetriedForever() {
        ClaimedJob job = claimed(4);

        worker.processNext();

        verify(queue).fail(eq(job), anyString());
        verifyNoInteractions(drafts);
    }

    private ClaimedJob claimed(int attempt) {
        ClaimedJob job = new ClaimedJob(7, TASK, attempt, OffsetDateTime.now());
        when(queue.claim(any())).thenReturn(Optional.of(job));
        return job;
    }
}
