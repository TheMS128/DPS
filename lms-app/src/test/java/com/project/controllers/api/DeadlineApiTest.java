package com.project.controllers.api;

import com.project.dto.api.ApiTime;
import com.project.models.Group;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Subject;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ближайшие сроки: только невыполненные и видимые студенту задания на две недели вперёд.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DeadlineApiTest {

    private static final LocalDateTime NOW = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    private Group group;
    private User student;
    private User classmate;
    private Subject networks;

    @BeforeEach
    void createCourse() {
        group = persist(Group.builder().groupName("DUE-1").build());
        student = createUser("due-student@test.com", Role.ROLE_STUDENT, group);
        classmate = createUser("due-classmate@test.com", Role.ROLE_STUDENT, group);
        networks = createSubject("Сети", ContentStatus.PUBLISHED, group);
    }

    @Test
    void tasksOfAllSubjectsAreSortedByDeadline() throws Exception {
        LabWork lab = createLab(networks, "ЛР", NOW.plusDays(5), ContentStatus.PUBLISHED);
        com.project.models.Test test = createTest(createSubject("Базы", ContentStatus.PUBLISHED, group), "Тест", NOW.plusDays(2));

        deadlines(student).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", contains("Тест", "ЛР")))
                .andExpect(jsonPath("$[0].kind").value("TEST"))
                .andExpect(jsonPath("$[0].id").value(test.getId()))
                .andExpect(jsonPath("$[0].subjectTitle").value("Базы"))
                .andExpect(jsonPath("$[0].mandatory").value(false))
                .andExpect(jsonPath("$[0].deadline").value(ApiTime.toInstant(NOW.plusDays(2)).toString()))
                .andExpect(jsonPath("$[1].kind").value("LAB"))
                .andExpect(jsonPath("$[1].id").value(lab.getId()))
                .andExpect(jsonPath("$[1].subjectId").value(networks.getId()))
                .andExpect(jsonPath("$[1].mandatory").value(true));
    }

    @Test
    void onlyNextTwoWeeksAreShown() throws Exception {
        createLab(networks, "Прошла", NOW.minusHours(1), ContentStatus.PUBLISHED);
        createLab(networks, "Без срока", null, ContentStatus.PUBLISHED);
        createLab(networks, "Скоро", NOW.plusHours(1), ContentStatus.PUBLISHED);
        createLab(networks, "Последний день", NOW.plusDays(14).minusHours(1), ContentStatus.PUBLISHED);
        createLab(networks, "Нескоро", NOW.plusDays(14).plusHours(1), ContentStatus.PUBLISHED);

        deadlines(student).andExpect(jsonPath("$[*].title", contains("Скоро", "Последний день")));
    }

    @Test
    void doneTasksAreSkipped() throws Exception {
        LabWork submitted = createLab(networks, "Сдана", NOW.plusDays(1), ContentStatus.PUBLISHED);
        LabWork ofClassmate = createLab(networks, "Сдал другой", NOW.plusDays(2), ContentStatus.PUBLISHED);
        com.project.models.Test passed = createTest(networks, "Пройден", NOW.plusDays(3));
        com.project.models.Test started = createTest(networks, "Начат", NOW.plusDays(4));
        submit(submitted, student);
        submit(ofClassmate, classmate);
        attempt(passed, student, true);
        attempt(started, student, false);

        deadlines(student).andExpect(jsonPath("$[*].title", contains("Сдал другой", "Начат")));
    }

    @Test
    void hiddenAndForeignTasksAreSkipped() throws Exception {
        createLab(networks, "Черновик", NOW.plusDays(1), ContentStatus.HIDDEN);
        createLab(createSubject("Скрытый", ContentStatus.HIDDEN, group), "В скрытом", NOW.plusDays(1), ContentStatus.PUBLISHED);
        Group other = persist(Group.builder().groupName("DUE-2").build());
        createLab(createSubject("Чужой", ContentStatus.PUBLISHED, other), "Чужая", NOW.plusDays(1), ContentStatus.PUBLISHED);

        deadlines(student).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void doneTasksDoNotTakePlacesInTheLimit() throws Exception {
        submit(createLab(networks, "Сдана", NOW.plusHours(1), ContentStatus.PUBLISHED), student);
        for (int day = 1; day <= 11; day++) {
            createLab(networks, "ЛР " + day, NOW.plusDays(day), ContentStatus.PUBLISHED);
        }

        deadlines(student).andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].title").value("ЛР 1"))
                .andExpect(jsonPath("$[9].title").value("ЛР 10"));
    }

    @Test
    void onlyStudentsHaveDeadlines() throws Exception {
        for (Role role : Set.of(Role.ROLE_TEACHER, Role.ROLE_DEANERY, Role.ROLE_ADMIN)) {
            deadlines(createUser(role + "@due.test", role, null)).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/deadlines")).andExpect(status().isUnauthorized());
    }

    private ResultActions deadlines(User reader) throws Exception {
        em.flush();
        em.clear();
        return mockMvc.perform(get("/api/deadlines")
                .with(user(reader.getEmail()).authorities(new SimpleGrantedAuthority(reader.getRole().name()))));
    }

    private Subject createSubject(String title, ContentStatus status, Group enrolled) {
        Subject subject = persist(Subject.builder().title(title).status(status).assessmentType(AssessmentType.EXAM)
                .enrolledGroups(Set.of(enrolled)).build());
        sectionService.createDefaultSections(subject);
        return subject;
    }

    private LabWork createLab(Subject subject, String title, LocalDateTime deadline, ContentStatus status) {
        LabWork lab = persist(LabWork.builder().title(title).deadline(deadline).status(status).subject(subject).build());
        sectionService.placeItem(subject, null, CourseItemType.LAB, lab.getId());
        return lab;
    }

    private com.project.models.Test createTest(Subject subject, String title, LocalDateTime deadline) {
        com.project.models.Test test = persist(com.project.models.Test.builder().title(title).deadline(deadline)
                .isMandatory(false).status(ContentStatus.PUBLISHED).subject(subject).build());
        sectionService.placeItem(subject, null, CourseItemType.TEST, test.getId());
        return test;
    }

    private void submit(LabWork lab, User author) {
        LabSubmission submission = LabSubmission.builder().labWork(lab).student(author).build();
        submission.addVersion(NOW, false);
        persist(submission);
    }

    private void attempt(com.project.models.Test test, User author, boolean completed) {
        persist(TestAttempt.builder().test(test).student(author).score(0f).isCompleted(completed).startTime(NOW).build());
    }

    private User createUser(String email, Role role, Group userGroup) {
        return persist(User.builder().email(email).password("-").fullName(email).role(role).group(userGroup).build());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }
}
