package com.project.controllers.admin;

import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Сеансы после изменения учётной записи администратором.
 * Без {@code @Transactional}: сеансы завершаются только после настоящей фиксации транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountSessionTest {

    private static final String PASSWORD = "old-password";
    private static final String ADMIN = "session-admin@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private PasswordEncoder encoder;

    private final List<Object> created = new ArrayList<>();
    private MockHttpSession admin;

    @BeforeEach
    void loginAdmin() throws Exception {
        createUser(ADMIN, Role.ROLE_ADMIN);
        admin = login(ADMIN, PASSWORD);
    }

    @AfterEach
    void cleanUp() {
        transaction.executeWithoutResult(_ -> {
            for (Object entity : created.reversed()) {
                Object managed = em.find(entity.getClass(), em.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity));
                if (managed != null) {
                    em.remove(managed);
                }
            }
        });
    }

    @ParameterizedTest
    @CsvSource({"student,ROLE_STUDENT", "teacher,ROLE_TEACHER", "deanery,ROLE_DEANERY"})
    void newPasswordClosesSessions(String kind, Role role) throws Exception {
        User user = createUser("session-user@test.com", role);
        MockHttpSession first = login(user.getEmail(), PASSWORD);
        MockHttpSession second = login(user.getEmail(), PASSWORD);

        edit(kind, user, user.getEmail(), "new-password");

        expectClosed(first);
        expectClosed(second);
        expectOpen(admin);
        expectOpen(login(user.getEmail(), "new-password"));
    }

    @ParameterizedTest
    @CsvSource({"student,ROLE_STUDENT", "teacher,ROLE_TEACHER", "deanery,ROLE_DEANERY"})
    void newEmailClosesSessions(String kind, Role role) throws Exception {
        User user = createUser("session-user@test.com", role);
        MockHttpSession session = login(user.getEmail(), PASSWORD);

        edit(kind, user, "session-renamed@test.com", "");

        expectClosed(session);
        expectOpen(login("session-renamed@test.com", PASSWORD));
    }

    @ParameterizedTest
    @CsvSource({"student,ROLE_STUDENT", "teacher,ROLE_TEACHER", "deanery,ROLE_DEANERY"})
    void deletionClosesSessions(String kind, Role role) throws Exception {
        User user = createUser("session-user@test.com", role);
        MockHttpSession session = login(user.getEmail(), PASSWORD);

        delete(kind, user).andExpect(flash().attributeCount(0));

        assertThat(exists(user)).isFalse();
        expectClosed(session);
    }

    @ParameterizedTest
    @CsvSource({"student,ROLE_STUDENT", "teacher,ROLE_TEACHER", "deanery,ROLE_DEANERY"})
    void otherChangesKeepSessions(String kind, Role role) throws Exception {
        User user = createUser("session-user@test.com", role);
        MockHttpSession session = login(user.getEmail(), PASSWORD);

        edit(kind, user, user.getEmail(), "");

        expectOpen(session);
    }

    @Test
    void failedDeletionIsReported() throws Exception {
        User student = createUser("session-user@test.com", Role.ROLE_STUDENT);
        Subject subject = persist(Subject.builder().title("Сети").status(ContentStatus.HIDDEN)
                .assessmentType(AssessmentType.EXAM).build());
        LabWork lab = persist(LabWork.builder().title("Сокеты").maxScore(10).status(ContentStatus.HIDDEN).subject(subject).build());
        LabSubmission submission = new LabSubmission();
        submission.setLabWork(lab);
        submission.setStudent(student);
        submission.setSubmissionTime(LocalDateTime.now());
        submission.setIsLate(false);
        persist(submission);
        MockHttpSession session = login(student.getEmail(), PASSWORD);

        var refusal = delete("student", student).andExpect(redirectedUrl("/admin/students"))
                .andExpect(flash().attributeExists("errorMessage")).andReturn();

        mockMvc.perform(get("/admin/students").session(admin).flashAttrs(refusal.getFlashMap()))
                .andExpect(content().string(containsString("Не удалось удалить студента")));
        assertThat(exists(student)).isTrue();
        expectOpen(session);
    }

    private ResultActions edit(String kind, User user, String email, String password) throws Exception {
        return mockMvc.perform(post("/admin/" + kind + "/edit").session(admin).with(csrf())
                .param("id", user.getId()).param("fullName", "Новое Имя").param("email", email).param("password", password))
                .andExpect(status().is3xxRedirection());
    }

    private ResultActions delete(String kind, User user) throws Exception {
        return mockMvc.perform(post("/admin/" + kind + "/delete").session(admin).with(csrf()).param("id", user.getId()))
                .andExpect(status().is3xxRedirection());
    }

    private MockHttpSession login(String email, String password) throws Exception {
        var result = mockMvc.perform(formLogin("/login").user(email).password(password)).andExpect(redirectedUrl("/")).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private void expectOpen(MockHttpSession session) throws Exception {
        mockMvc.perform(get("/").session(session)).andExpect(status().isOk());
    }

    private void expectClosed(MockHttpSession session) throws Exception {
        mockMvc.perform(get("/").session(session)).andExpect(redirectedUrl("/login?expired"));
    }

    private boolean exists(User user) {
        return Boolean.TRUE.equals(transaction.execute(_ -> em.find(User.class, user.getId()) != null));
    }

    private User createUser(String email, Role role) {
        return persist(User.builder().email(email).password(encoder.encode(PASSWORD)).fullName("Имя").role(role).build());
    }

    private <T> T persist(T entity) {
        transaction.executeWithoutResult(_ -> em.persist(entity));
        created.add(entity);
        return entity;
    }
}
