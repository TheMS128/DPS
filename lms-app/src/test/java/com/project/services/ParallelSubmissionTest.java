package com.project.services;

import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.services.lab.LabService;
import com.project.services.subject.SubjectTestService;
import com.project.storage.FileStorage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Одновременные запросы одного пользователя. Без общей транзакции: нужны настоящие параллельные соединения.
 */
@SpringBootTest
@ActiveProfiles("test")
class ParallelSubmissionTest {

    private static final String EMAIL = "parallel@test.com";
    private static final int THREADS = 6;

    @Autowired
    private SubjectTestService testService;

    @Autowired
    private LabService labService;

    @Autowired
    private EntityManager em;

    @Autowired
    private TransactionTemplate transaction;

    @MockitoBean
    private FileStorage fileStorage;

    private com.project.models.Test test;
    private LabWork lab;

    @BeforeEach
    void createCourse() {
        when(fileStorage.store(anyString(), anyString(), any(), anyLong())).thenReturn("key");
        transaction.executeWithoutResult(_ -> {
            em.persist(User.builder().email(EMAIL).password("-").fullName("Админ").role(Role.ROLE_ADMIN).build());
            Subject subject = Subject.builder().title("Параллельный").build();
            em.persist(subject);
            test = com.project.models.Test.builder().title("Тест").subject(subject).build();
            em.persist(test);
            lab = LabWork.builder().title("Лабораторная").subject(subject).build();
            em.persist(lab);
        });
    }

    @AfterEach
    void deleteCourse() {
        transaction.executeWithoutResult(_ -> {
            List.of("TestAttempt", "LabSubmission").forEach(this::removeAll);
            em.remove(em.find(com.project.models.Test.class, test.getId()));
            em.remove(em.find(LabWork.class, lab.getId()));
            em.flush();
            em.remove(em.find(Subject.class, lab.getSubject().getId()));
            em.createQuery("delete from User where email = :email").setParameter("email", EMAIL).executeUpdate();
        });
    }

    @Test
    void onlyOneAttemptIsStarted() throws Exception {
        inParallel(() -> {
            testService.startAttempt(test.getId(), EMAIL);
            return null;
        });

        assertThat(em.createQuery("from TestAttempt", TestAttempt.class).getResultList()).hasSize(1);
    }

    @Test
    void onlyOneLabSubmissionIsCreated() throws Exception {
        inParallel(() -> {
            labService.submitLab(lab.getId(), List.of(new MockMultipartFile("files", "a.docx", null, new byte[]{1})), EMAIL);
            return null;
        });

        assertThat(em.createQuery("from LabSubmission", LabSubmission.class).getResultList()).hasSize(1);
        assertThat(em.createQuery("select number from LabSubmissionVersion order by number", Integer.class).getResultList())
                .containsExactly(1, 2, 3, 4, 5, 6);
    }

    private void inParallel(Callable<Void> action) throws Exception {
        CountDownLatch ready = new CountDownLatch(THREADS);
        try (var executor = Executors.newFixedThreadPool(THREADS)) {
            List<Future<Void>> results = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    ready.await();
                    return action.call();
                }));
            }
            for (Future<Void> result : results) {
                result.get();
            }
        }
    }

    private void removeAll(String entity) {
        em.createQuery("from " + entity, Object.class).getResultList().forEach(em::remove);
        em.flush();
    }
}
