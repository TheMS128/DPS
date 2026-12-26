package com.project.services.subject;

import com.project.services.subject.SubjectTestService.ExpiredAttempt;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExpiredAttemptJobTest {

    @Test
    void failureDoesNotStopOtherAttempts() {
        SubjectTestService service = mock(SubjectTestService.class);
        ExpiredAttempt broken = new ExpiredAttempt(1L, "a@test.com");
        ExpiredAttempt next = new ExpiredAttempt(2L, "b@test.com");
        when(service.findExpiredAttempts()).thenReturn(List.of(broken, next));
        doThrow(new IllegalStateException("сбой")).when(service).closeExpiredAttempt(broken);

        new ExpiredAttemptJob(service).closeExpiredAttempts();

        verify(service).closeExpiredAttempt(next);
    }
}
