package com.project.controllers.api;

import com.jayway.jsonpath.JsonPath;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.SubjectGrade;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Удаление записей администратором и отзыв токенов пользователя.
 * Без {@code @Transactional}: база проверяет связи при настоящей фиксации транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminDeletionApiTest {

    private static final String PASSWORD = "old-password";
    private static final String USERS = "/api/admin/users/";
    private static final String SUBJECTS = "/api/admin/subjects/";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private PasswordEncoder encoder;

    private final List<Object> created = new ArrayList<>();
    private User student;
    private User teacher;
    private Subject subject;
    private LabWork lab;
    private com.project.models.Test test;

    @BeforeEach
    void createCourse() {
        student = createUser("deletion-student@test.com", Role.ROLE_STUDENT);
        teacher = createUser("deletion-teacher@test.com", Role.ROLE_TEACHER);
        subject = persist(Subject.builder().title("Удаляемый").status(ContentStatus.HIDDEN)
                .assessmentType(AssessmentType.EXAM).build());
        lab = persist(LabWork.builder().title("Сокеты").maxScore(10).status(ContentStatus.HIDDEN).subject(subject).build());
        test = persist(com.project.models.Test.builder().title("Протоколы").subject(subject)
                .status(ContentStatus.HIDDEN).build());
    }

    @AfterEach
    void cleanUp() {
        for (Object entity : created.reversed()) {
            transaction.executeWithoutResult(_ -> {
                Object managed = find(entity);
                if (managed != null) {
                    em.remove(managed);
                }
            });
        }
    }

    @Test
    void subjectIsDeletedWithMaterialsAndSubmissions() throws Exception {
        LabSubmission submission = submit();

        perform(delete(SUBJECTS + subject.getId())).andExpect(status().isNoContent());

        assertThat(List.of(subject, lab, test, submission)).allMatch(entity -> find(entity) == null);
        assertThat(find(student)).isNotNull();
    }

    @Test
    void subjectWithGradesOrAttemptsIsKept() throws Exception {
        SubjectGrade grade = grade();
        refuse(SUBJECTS + subject.getId(), "Предмет можно скрыть");
        remove(grade);

        attempt();
        refuse(SUBJECTS + subject.getId(), "Предмет можно скрыть");
        assertThat(List.of(subject, lab, test)).allMatch(entity -> find(entity) != null);
    }

    @Test
    void studentWithResultsIsKept() throws Exception {
        LabSubmission submission = submit();
        refuse(USERS + student.getId(), "заблокируйте");
        remove(submission);

        TestAttempt attempt = attempt();
        refuse(USERS + student.getId(), "заблокируйте");
        remove(attempt);

        grade();
        refuse(USERS + student.getId(), "заблокируйте");
        refuse(USERS + teacher.getId(), "заблокируйте");
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = "ROLE_ADMIN", mode = EnumSource.Mode.EXCLUDE)
    void deletedAndBlockedUsersLoseTokens(Role role) throws Exception {
        User user = createUser("deletion-user@test.com", role);
        String token = login(user);
        perform(json(put(USERS + user.getId() + "/blocked"), "{\"blocked\": true}")).andExpect(status().isOk());
        expectToken(token, false);
        perform(json(put(USERS + user.getId() + "/blocked"), "{\"blocked\": false}")).andExpect(status().isOk());

        token = login(user);
        perform(delete(USERS + user.getId())).andExpect(status().isNoContent());
        expectToken(token, false);
        perform(get(USERS + user.getId())).andExpect(status().isNotFound());
    }

    @Test
    void onlyNewPasswordRevokesTokens() throws Exception {
        String token = login(student);
        String form = "{\"role\": \"ROLE_STUDENT\", \"fullName\": \"Имя\", \"email\": \"%s\", \"password\": \"%s\"}";

        perform(json(put(USERS + student.getId()), form.formatted(student.getEmail(), ""))).andExpect(status().isOk());
        expectToken(token, true);

        perform(json(put(USERS + student.getId()), form.formatted(student.getEmail(), "new-password")))
                .andExpect(status().isOk());
        expectToken(token, false);
    }

    private void refuse(String url, String advice) throws Exception {
        perform(delete(url)).andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString(advice)));
    }

    private String login(User user) throws Exception {
        String body = mockMvc.perform(json(post("/api/auth/token"),
                "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(user.getEmail(), PASSWORD)))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private void expectToken(String token, boolean valid) throws Exception {
        mockMvc.perform(get("/api/session").header("Authorization", "Bearer " + token))
                .andExpect(valid ? status().isOk() : status().isUnauthorized());
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(csrf()).with(user("deletion-admin@test.com").roles("ADMIN")));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private LabSubmission submit() {
        LabSubmission submission = new LabSubmission();
        submission.setLabWork(lab);
        submission.setStudent(student);
        submission.addVersion(LocalDateTime.now(), false);
        return persist(submission);
    }

    private TestAttempt attempt() {
        return persist(TestAttempt.builder().test(test).student(student).startTime(LocalDateTime.now())
                .isCompleted(true).score(5f).build());
    }

    private SubjectGrade grade() {
        return persist(SubjectGrade.builder().subject(subject).student(student).calculatedScore(50f)
                .isSigned(true).signedByTeacher(teacher).build());
    }

    private User createUser(String email, Role role) {
        return persist(User.builder().email(email).password(encoder.encode(PASSWORD)).fullName("Имя").role(role).build());
    }

    private <T> T persist(T entity) {
        transaction.executeWithoutResult(_ -> em.persist(entity));
        created.add(entity);
        return entity;
    }

    private void remove(Object entity) {
        transaction.executeWithoutResult(_ -> em.remove(find(entity)));
    }

    private Object find(Object entity) {
        return em.find(entity.getClass(), em.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity));
    }
}
