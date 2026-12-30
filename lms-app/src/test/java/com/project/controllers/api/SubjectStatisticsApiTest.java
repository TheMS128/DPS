package com.project.controllers.api;

import com.project.models.Group;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Статистика предмета для преподавателя: распределение баллов, непроверенные решения и доля неуспевающих.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SubjectStatisticsApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    private Group group;
    private User teacher;
    private Subject subject;
    private LabWork lab;
    private int created;

    @BeforeEach
    void createCourse() {
        group = persist(Group.builder().groupName("TSTAT-1").build());
        teacher = createUser(Role.ROLE_TEACHER, null);
        subject = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED)
                .assessmentType(AssessmentType.EXAM).enrolledGroups(Set.of(group)).teachers(Set.of(teacher)).build());
        sectionService.createDefaultSections(subject);
        lab = createLab(ContentStatus.PUBLISHED);
    }

    @Test
    void boundaryScoresBelongToLowerRange() throws Exception {
        for (float score : new float[]{0, 60, 60.5f, 72, 72.5f, 90, 90.5f, 100}) {
            submit(lab, createUser(Role.ROLE_STUDENT, group), score);
        }

        statistics(teacher).andExpect(status().isOk())
                .andExpect(jsonPath("$.subjectTitle").value("Сети"))
                .andExpect(jsonPath("$.students").value(8))
                .andExpect(jsonPath("$.ranges[*].from", contains(0, 61, 73, 91)))
                .andExpect(jsonPath("$.ranges[*].to", contains(60, 72, 90, 100)))
                .andExpect(jsonPath("$.ranges[*].students", contains(2, 2, 2, 2)))
                .andExpect(jsonPath("$.failingStudents").value(2))
                .andExpect(jsonPath("$.failingPercent").value(25));
    }

    @Test
    void creditIsPassedWithExactlySixty() throws Exception {
        submit(lab, createUser(Role.ROLE_STUDENT, group), 60f);
        createUser(Role.ROLE_STUDENT, group);
        createUser(Role.ROLE_STUDENT, group);
        em.find(Subject.class, subject.getId()).setAssessmentType(AssessmentType.CREDIT);

        statistics(teacher).andExpect(jsonPath("$.ranges[0].students").value(3))
                .andExpect(jsonPath("$.failingStudents").value(2))
                .andExpect(jsonPath("$.failingPercent").value(67));
    }

    @Test
    void onlyLatestVersionsOfStudentsInPublishedLabsWaitForReview() throws Exception {
        submit(lab, createUser(Role.ROLE_STUDENT, group), null, null);
        submit(lab, createUser(Role.ROLE_STUDENT, group), 50f, null);
        submit(lab, createUser(Role.ROLE_STUDENT, group), null, 50f);
        submit(createLab(ContentStatus.HIDDEN), createUser(Role.ROLE_STUDENT, group), (Float) null);
        submit(lab, teacher, (Float) null);
        submit(lab, createUser(Role.ROLE_STUDENT, persist(Group.builder().groupName("TSTAT-2").build())), (Float) null);

        statistics(teacher).andExpect(jsonPath("$.students").value(4)).andExpect(jsonPath("$.uncheckedLabs").value(2));
    }

    @Test
    void subjectWithoutStudentsHasNoPercent() throws Exception {
        statistics(teacher).andExpect(status().isOk())
                .andExpect(jsonPath("$.students").value(0))
                .andExpect(jsonPath("$.ranges[*].students", contains(0, 0, 0, 0)))
                .andExpect(jsonPath("$.uncheckedLabs").value(0))
                .andExpect(jsonPath("$.failingPercent").isEmpty());
    }

    @Test
    void accessIsLimitedToTeachersOfSubjectAndAdmin() throws Exception {
        statistics(createUser(Role.ROLE_ADMIN, null)).andExpect(status().isOk());
        statistics(createUser(Role.ROLE_TEACHER, null)).andExpect(status().isForbidden());
        statistics(createUser(Role.ROLE_STUDENT, group)).andExpect(status().isForbidden());
        statistics(createUser(Role.ROLE_DEANERY, null)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/subjects/{id}/course-statistics", subject.getId())).andExpect(status().isUnauthorized());
    }

    private ResultActions statistics(User reader) throws Exception {
        em.flush();
        em.clear();
        return mockMvc.perform(get("/api/subjects/{id}/course-statistics", subject.getId())
                .with(user(reader.getEmail()).authorities(new SimpleGrantedAuthority(reader.getRole().name()))));
    }

    private LabWork createLab(ContentStatus status) {
        LabWork added = persist(LabWork.builder().title("ЛР").maxScore(100).status(status).subject(subject).build());
        sectionService.placeItem(subject, null, CourseItemType.LAB, added.getId());
        return added;
    }

    /**
     * @param scores оценки версий, начиная с первой; {@code null} — версия не проверена
     */
    private void submit(LabWork target, User author, Float... scores) {
        LabSubmission submission = LabSubmission.builder().labWork(target).student(author).build();
        for (Float score : scores) {
            submission.addVersion(LocalDateTime.now(), false).setScore(score);
        }
        persist(submission);
    }

    private User createUser(Role role, Group userGroup) {
        String email = "tstat-" + created++ + "@test.com";
        return persist(User.builder().email(email).password("-").fullName(email).role(role).group(userGroup).build());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }
}
