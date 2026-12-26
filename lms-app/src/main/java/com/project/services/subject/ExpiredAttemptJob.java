package com.project.services.subject;

import com.project.services.subject.SubjectTestService.ExpiredAttempt;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Закрывает попытки, время которых вышло, а студент их не завершил: иначе преподаватель не увидел бы результат.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExpiredAttemptJob {

    private final SubjectTestService testService;

    /**
     * Каждая попытка закрывается в своей транзакции, поэтому ошибка в одной не мешает остальным.
     */
    @Scheduled(initialDelay = 1, fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void closeExpiredAttempts() {
        for (ExpiredAttempt attempt : testService.findExpiredAttempts()) {
            try {
                testService.closeExpiredAttempt(attempt);
            } catch (RuntimeException e) {
                log.error("Failed to close expired attempt ID: {}", attempt.id(), e);
            }
        }
    }
}
