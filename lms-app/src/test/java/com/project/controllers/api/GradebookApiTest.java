package com.project.controllers.api;

import com.project.models.Group;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.SubjectGrade;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.services.coursecontent.CourseSectionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Результаты теста и ведомость видит и меняет только преподаватель предмета или администратор.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GradebookApiTest {

    private static final String OWNER = "grades-owner@test.com";
    private static final String STRANGER = "grades-stranger@test.com";
    private static final String ADMIN = "grades-admin@test.com";
    private static final String DEANERY = "grades-deanery@test.com";
    private static final String STUDENT = "grades-student@test.com";

    private static final LocalDateTime LAST_ATTEMPT = LocalDateTime.of(2026, 12, 20, 10, 30);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    private Subject subject;
    private LabWork lab;
    private com.project.models.Test test;
    private User student;
    private User classmate;

    @BeforeEach
    void createCourse() {
        createUser(ADMIN, "Админ", Role.ROLE_ADMIN, null);
        createUser(DEANERY, "Деканат", Role.ROLE_DEANERY, null);
        createUser(STRANGER, "Чужой", Role.ROLE_TEACHER, null);
        Group second = persist(Group.builder().groupName("ОЦЕНКИ-2").build());
        Group first = persist(Group.builder().groupName("ОЦЕНКИ-1").build());
        student = createUser(STUDENT, "Яковлев Ян", Role.ROLE_STUDENT, first);
        classmate = createUser("grades-classmate@test.com", "Антонов Антон", Role.ROLE_STUDENT, first);
        createUser("grades-other@test.com", "Абрамов Артём", Role.ROLE_STUDENT, second);
        subject = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED).assessmentType(AssessmentType.EXAM)
                .teachers(Set.of(createUser(OWNER, "Учитель", Role.ROLE_TEACHER, null)))
                .enrolledGroups(Set.of(first, second)).build());
        sectionService.createDefaultSections(subject);
        lab = persist(LabWork.builder().title("Маршрутизация").maxScore(70).isMandatory(true)
                .status(ContentStatus.PUBLISHED).subject(subject).build());
        sectionService.placeItem(subject, null, CourseItemType.LAB, lab.getId());
        test = persist(com.project.models.Test.builder().title("Протоколы").isMandatory(true)
                .status(ContentStatus.PUBLISHED).subject(subject).build());
        sectionService.placeItem(subject, null, CourseItemType.TEST, test.getId());
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void testResultsShowBestScoreAndLastAttempt(String email) throws Exception {
        attempt(student, 12, LAST_ATTEMPT.minusDays(2), true);
        attempt(student, 7.5f, LAST_ATTEMPT, true);
        attempt(student, 30, LAST_ATTEMPT.plusDays(1), false);
        attempt(classmate, 20, LAST_ATTEMPT.minusDays(1), true);

        perform(get(resultsUrl()), email)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.testTitle").value("Протоколы"))
                .andExpect(jsonPath("$.subjectId").value(subject.getId()))
                .andExpect(jsonPath("$.results[*].studentName", contains("Антонов Антон", "Яковлев Ян")))
                .andExpect(jsonPath("$.results[*].bestScore", contains(20.0, 12.0)))
                .andExpect(jsonPath("$.results[*].attempts", contains(1, 2)))
                .andExpect(jsonPath("$.results[1].studentId").value(student.getId()))
                .andExpect(jsonPath("$.results[1].groupName").value("ОЦЕНКИ-1"))
                .andExpect(jsonPath("$.results[1].lastAttemptAt")
                        .value(LAST_ATTEMPT.atZone(ZoneId.systemDefault()).toInstant().toString()));
    }

    @Test
    void testWithoutAttemptsHasEmptyResults() throws Exception {
        perform(get(resultsUrl()), OWNER).andExpect(status().isOk()).andExpect(jsonPath("$.results", empty()));
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void gradebookIsSortedAndExplainsWhatIsMissing(String email) throws Exception {
        grade(student, 50);

        perform(get(url("")), email)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subjectTitle").value("Сети"))
                .andExpect(jsonPath("$.assessmentType").value("EXAM"))
                .andExpect(jsonPath("$.students[*].studentName",
                        contains("Антонов Антон", "Яковлев Ян", "Абрамов Артём")))
                .andExpect(jsonPath("$.students[0].missingWorks", contains("Маршрутизация", "Протоколы")))
                .andExpect(jsonPath("$.students[1].calculatedScore").value(50.0))
                .andExpect(jsonPath("$.students[1].manualScore").isEmpty())
                .andExpect(jsonPath("$.students[1].missingWorks", contains("Протоколы")))
                .andExpect(jsonPath("$.students[1].grade").value("2 (Неудовл.)"))
                .andExpect(jsonPath("$.students[1].passing").value(false))
                .andExpect(jsonPath("$.students[1].signed").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {STRANGER, STUDENT, DEANERY})
    void othersAreDenied(String email) throws Exception {
        perform(get(resultsUrl()), email).andExpect(status().isForbidden());
        perform(get(url("")), email).andExpect(status().isForbidden());
        perform(adjust("{\"score\": 100, \"comment\": \"Причина\"}"), email).andExpect(status().isForbidden());
        perform(sign(student), email).andExpect(status().isForbidden());

        assertThat(grades()).isEmpty();
    }

    @Test
    void adjustedScoreReplacesCalculatedOne() throws Exception {
        grade(student, 50);

        perform(adjust("{\"score\": 75.5, \"comment\": \" Олимпиада \"}"), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[1].calculatedScore").value(50.0))
                .andExpect(jsonPath("$.students[1].manualScore").value(75.5))
                .andExpect(jsonPath("$.students[1].comment").value("Олимпиада"))
                .andExpect(jsonPath("$.students[1].grade").value("4 (Хорошо)"))
                .andExpect(jsonPath("$.students[1].passing").value(true))
                .andExpect(jsonPath("$.students[1].missingWorks", empty()))
                .andExpect(jsonPath("$.students[1].signed").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"score\": 80}",
            "{\"score\": 80, \"comment\": \"  \"}",
            "{\"comment\": \"Причина\"}",
            "{\"score\": 100.5, \"comment\": \"Причина\"}",
            "{\"score\": -1, \"comment\": \"Причина\"}"})
    void wrongAdjustmentIsRejected(String body) throws Exception {
        perform(adjust(body), OWNER).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").isNotEmpty());

        assertThat(grades()).isEmpty();
    }

    @Test
    void signedGradeCannotBeChanged() throws Exception {
        grade(student, 70);
        attempt(student, 25, LAST_ATTEMPT, true);

        perform(sign(student), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[1].signed").value(true))
                .andExpect(jsonPath("$.students[1].grade").value("5 (Отлично)"));
        perform(sign(student), OWNER).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Оценка уже утверждена."));
        perform(adjust("{\"score\": 61, \"comment\": \"Причина\"}"), OWNER).andExpect(status().isConflict());

        assertThat(grades()).singleElement().satisfies(saved -> {
            assertThat(saved.getManualScore()).isNull();
            assertThat(saved.getSignedByTeacher().getEmail()).isEqualTo(OWNER);
        });
    }

    @Test
    void unfinishedAndFailingGradesAreNotSigned() throws Exception {
        perform(sign(student), OWNER).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("Маршрутизация, Протоколы")));

        perform(adjust("{\"score\": 60, \"comment\": \"Причина\"}"), OWNER).andExpect(status().isOk());
        perform(sign(student), OWNER).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("неудовлетворительную")));

        assertThat(grades()).singleElement().satisfies(saved -> assertThat(saved.getIsSigned()).isFalse());
    }

    @Test
    void studentOfAnotherCourseIsRejected() throws Exception {
        User outsider = createUser("grades-outsider@test.com", "Посторонний", Role.ROLE_STUDENT, null);

        perform(sign(outsider), OWNER).andExpect(status().isConflict());
        perform(post(url("/no-such-student/signature")), OWNER).andExpect(status().isNotFound());
    }

    @Test
    void missingSubjectAndTestAreNotFound() throws Exception {
        perform(get("/api/subjects/999999/gradebook"), ADMIN).andExpect(status().isNotFound());
        perform(get("/api/tests/999999/results"), ADMIN).andExpect(status().isNotFound());
    }

    private String resultsUrl() {
        return "/api/tests/" + test.getId() + "/results";
    }

    private String url(String part) {
        return "/api/subjects/" + subject.getId() + "/gradebook" + part;
    }

    private MockHttpServletRequestBuilder adjust(String body) {
        return put(url("/" + student.getId() + "/score")).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private MockHttpServletRequestBuilder sign(User target) {
        return post(url("/" + target.getId() + "/signature"));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String email) throws Exception {
        sync();
        Role role = em.createQuery("select role from User where email = :email", Role.class)
                .setParameter("email", email).getSingleResult();
        ResultActions result = mockMvc.perform(request.with(csrf())
                .with(user(email).authorities(new SimpleGrantedAuthority(role.name()))));
        sync();
        return result;
    }

    private List<SubjectGrade> grades() {
        return em.createQuery("from SubjectGrade where subject.id = :id", SubjectGrade.class)
                .setParameter("id", subject.getId()).getResultList();
    }

    private void grade(User author, float score) {
        LabSubmission submission = LabSubmission.builder().labWork(lab).student(author).build();
        submission.addVersion(LAST_ATTEMPT, false).setScore(score);
        persist(submission);
    }

    private void attempt(User author, float score, LocalDateTime end, boolean completed) {
        persist(TestAttempt.builder().test(test).student(author).startTime(end.minusMinutes(10)).endTime(end)
                .score(score).isCompleted(completed).build());
    }

    private User createUser(String email, String name, Role role, Group group) {
        return persist(User.builder().email(email).password("-").fullName(name).role(role).group(group).build());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    private void sync() {
        em.flush();
        em.clear();
    }
}
