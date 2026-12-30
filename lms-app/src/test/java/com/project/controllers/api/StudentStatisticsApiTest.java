package com.project.controllers.api;

import com.project.dto.api.ApiTime;
import com.project.models.CourseSection;
import com.project.models.Group;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Question;
import com.project.models.Subject;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.models.question.TrueFalseContent;
import com.project.services.coursecontent.CourseSectionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Статистика студента: показатели считаются по видимым ему работам, чужие результаты не раскрываются.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StudentStatisticsApiTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 10, 1, 12, 0);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    private User student;
    private User classmate;
    private User outsider;
    private User teacher;
    private Subject subject;

    @BeforeEach
    void createCourse() {
        Group group = persist(Group.builder().groupName("STAT-1").build());
        Group otherGroup = persist(Group.builder().groupName("STAT-2").build());
        Group strangers = persist(Group.builder().groupName("STAT-3").build());
        student = createUser("stat-student@test.com", Role.ROLE_STUDENT, group);
        classmate = createUser("stat-classmate@test.com", Role.ROLE_STUDENT, group);
        createUser("stat-idle@test.com", Role.ROLE_STUDENT, group);
        User parallel = createUser("stat-parallel@test.com", Role.ROLE_STUDENT, otherGroup);
        outsider = createUser("stat-outsider@test.com", Role.ROLE_STUDENT, strangers);
        teacher = createUser("stat-teacher@test.com", Role.ROLE_TEACHER, null);
        subject = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED)
                .assessmentType(AssessmentType.EXAM).enrolledGroups(Set.of(group, otherGroup)).teachers(Set.of(teacher)).build());
        sectionService.createDefaultSections(subject);
        // Студент другой группы того же курса на среднее не влияет.
        submit(createLab("Дополнительная", 20, false, ContentStatus.PUBLISHED), parallel, 20f);
    }

    @Test
    void emptyCourseHasNoProgress() throws Exception {
        statistics(student).andExpect(status().isOk())
                .andExpect(jsonPath("$.subjectId").value(subject.getId()))
                .andExpect(jsonPath("$.subjectTitle").value("Сети"))
                .andExpect(jsonPath("$.score").value(0.0))
                .andExpect(jsonPath("$.requiredScore").value(0.0))
                .andExpect(jsonPath("$.progress").isEmpty())
                .andExpect(jsonPath("$.groupAverage").value(0.0))
                .andExpect(jsonPath("$.labs.done").value(0))
                .andExpect(jsonPath("$.labs.total").value(1))
                .andExpect(jsonPath("$.tests.total").value(0))
                .andExpect(jsonPath("$.attempts").isEmpty());
    }

    @Test
    void measuresFollowScoresOfStudentAndGroup() throws Exception {
        LabWork graded = createLab("ЛР 1", 40, true, ContentStatus.PUBLISHED);
        submit(graded, student, 30f);
        submit(graded, classmate, 15f);
        submit(createLab("ЛР 2", 30, true, ContentStatus.PUBLISHED), student, null);
        com.project.models.Test test = createTest("Тест", true, ContentStatus.PUBLISHED, 4, 6);
        attempt(test, student, 8f, START.plusDays(2));
        attempt(test, student, 5f, START);
        attempt(test, student, 9f, null);
        attempt(test, classmate, 10f, START.plusDays(1));
        attempt(createTest("Начатый", false, ContentStatus.PUBLISHED, 5), student, 3f, null);

        // Студент: 30 + 8, одногруппник: 15 + 10, третий в группе ничего не сдал.
        statistics(student).andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(38.0))
                .andExpect(jsonPath("$.requiredScore").value(80.0))
                .andExpect(jsonPath("$.progress").value(47))
                .andExpect(jsonPath("$.groupAverage").value(21.0))
                .andExpect(jsonPath("$.labs.done").value(2))
                .andExpect(jsonPath("$.labs.total").value(3))
                .andExpect(jsonPath("$.tests.done").value(1))
                .andExpect(jsonPath("$.tests.total").value(2))
                .andExpect(jsonPath("$.attempts.length()").value(1))
                .andExpect(jsonPath("$.attempts[0].testId").value(test.getId()))
                .andExpect(jsonPath("$.attempts[0].title").value("Тест"))
                .andExpect(jsonPath("$.attempts[0].maxScore").value(10))
                .andExpect(jsonPath("$.attempts[0].scores[*].score", contains(5.0, 8.0)))
                .andExpect(jsonPath("$.attempts[0].scores[0].finishedAt")
                        .value(ApiTime.toInstant(START).toString()));
    }

    @Test
    void hiddenWorksAreNotCounted() throws Exception {
        createLab("Черновик", 50, true, ContentStatus.HIDDEN);
        createTest("Черновик", true, ContentStatus.HIDDEN, 50);
        CourseSection hidden = persist(CourseSection.builder().title("Скрытый").status(ContentStatus.HIDDEN)
                .position(9).subject(subject).build());
        LabWork inHiddenSection = persist(lab("В скрытом разделе", 50, true, ContentStatus.PUBLISHED));
        sectionService.placeItem(subject, hidden.getId(), CourseItemType.LAB, inHiddenSection.getId());

        statistics(student).andExpect(status().isOk())
                .andExpect(jsonPath("$.requiredScore").value(0.0))
                .andExpect(jsonPath("$.labs.total").value(1))
                .andExpect(jsonPath("$.tests.total").value(0));
    }

    @Test
    void progressIsLimited() throws Exception {
        submit(createLab("ЛР 1", 10, true, ContentStatus.PUBLISHED), student, 10f);
        submit(createLab("ЛР 2", 10, false, ContentStatus.PUBLISHED), student, 10f);

        statistics(student).andExpect(jsonPath("$.score").value(20.0)).andExpect(jsonPath("$.progress").value(100));
    }

    @Test
    void requiredScoreIsLimitedLikeFinalScore() throws Exception {
        submit(createLab("ЛР 1", 100, true, ContentStatus.PUBLISHED), student, 100f);
        submit(createLab("ЛР 2", 100, true, ContentStatus.PUBLISHED), student, 100f);

        statistics(student).andExpect(jsonPath("$.requiredScore").value(100.0)).andExpect(jsonPath("$.progress").value(100));
    }

    @Test
    void othersHaveNoAccess() throws Exception {
        statistics(outsider).andExpect(status().isForbidden());
        statistics(teacher).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/subjects/{id}/statistics", subject.getId())).andExpect(status().isUnauthorized());

        em.find(Subject.class, subject.getId()).setStatus(ContentStatus.HIDDEN);
        statistics(student).andExpect(status().isForbidden());
    }

    @Test
    void missingSubjectIsNotFound() throws Exception {
        mockMvc.perform(get("/api/subjects/{id}/statistics", -1).with(as(student))).andExpect(status().isNotFound());
    }

    private ResultActions statistics(User reader) throws Exception {
        em.flush();
        em.clear();
        return mockMvc.perform(get("/api/subjects/{id}/statistics", subject.getId()).with(as(reader)));
    }

    private static RequestPostProcessor as(User reader) {
        return user(reader.getEmail()).authorities(new SimpleGrantedAuthority(reader.getRole().name()));
    }

    private LabWork createLab(String title, int maxScore, boolean mandatory, ContentStatus status) {
        LabWork lab = persist(lab(title, maxScore, mandatory, status));
        sectionService.placeItem(subject, null, CourseItemType.LAB, lab.getId());
        return lab;
    }

    private LabWork lab(String title, int maxScore, boolean mandatory, ContentStatus status) {
        return LabWork.builder().title(title).maxScore(maxScore).isMandatory(mandatory).status(status).subject(subject).build();
    }

    private com.project.models.Test createTest(String title, boolean mandatory, ContentStatus status, int... points) {
        com.project.models.Test test = persist(com.project.models.Test.builder().title(title).isMandatory(mandatory)
                .status(status).subject(subject).build());
        for (int value : points) {
            persist(Question.builder().test(test).text("Вопрос").points(value).content(new TrueFalseContent(true)).build());
        }
        sectionService.placeItem(subject, null, CourseItemType.TEST, test.getId());
        return test;
    }

    private void submit(LabWork lab, User author, Float score) {
        LabSubmission submission = LabSubmission.builder().labWork(lab).student(author).build();
        submission.addVersion(START, false).setScore(score);
        persist(submission);
    }

    /**
     * @param endTime {@code null} у незавершённой попытки
     */
    private void attempt(com.project.models.Test test, User author, float score, LocalDateTime endTime) {
        persist(TestAttempt.builder().test(test).student(author).score(score).isCompleted(endTime != null)
                .startTime(START).endTime(endTime).build());
    }

    private User createUser(String email, Role role, Group group) {
        return persist(User.builder().email(email).password("-").fullName(email).role(role).group(group).build());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }
}
