package com.project.controllers.api;

import com.project.models.CourseSection;
import com.project.models.Group;
import com.project.models.Lecture;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.services.coursecontent.CourseSectionService;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Сеанс и список предметов для интерфейса на React.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SubjectApiTest {

    private static final String TEACHER = "api-teacher@test.com";
    private static final String STUDENT = "api-student@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    @Autowired
    private SessionRegistry sessionRegistry;

    @BeforeEach
    void createCourse() {
        Group group = persist(Group.builder().groupName("API-1").build());
        User teacher = persist(User.builder().email(TEACHER).password("-").fullName("Преподаватель")
                .role(Role.ROLE_TEACHER).build());
        persist(User.builder().email(STUDENT).password("-").fullName("Студент").role(Role.ROLE_STUDENT).group(group).build());

        Subject open = createSubject("Открытый", ContentStatus.PUBLISHED, teacher, group);
        createSubject("Черновик", ContentStatus.HIDDEN, teacher, group);
        createSubject("Чужая группа", ContentStatus.PUBLISHED, teacher, null);

        addLecture(open, ContentStatus.PUBLISHED);
        addLecture(open, ContentStatus.HIDDEN);
        CourseSection hidden = persist(CourseSection.builder().title("Скрытый").status(ContentStatus.HIDDEN)
                .position(9).subject(open).build());
        Lecture inHiddenSection = persist(lecture(open, ContentStatus.PUBLISHED));
        sectionService.placeItem(open, hidden.getId(), CourseItemType.LECTURE, inHiddenSection.getId());
        em.flush();
        em.clear();
    }

    @Test
    void studentSeesPublishedSubjectsOfGroupAndCountsOnlyVisibleItems() throws Exception {
        getAs("/api/subjects", STUDENT, Role.ROLE_STUDENT).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Открытый"))
                .andExpect(jsonPath("$[0].lectureCount").value(1))
                .andExpect(jsonPath("$[0].testCount").value(0))
                .andExpect(jsonPath("$[0].groupCount").isEmpty())
                .andExpect(jsonPath("$[0].grade.score").value(0.0))
                .andExpect(jsonPath("$[0].grade.finalGrade").isEmpty());
    }

    @Test
    void teacherSeesOwnSubjectsWithEverything() throws Exception {
        getAs("/api/subjects", TEACHER, Role.ROLE_TEACHER).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].title").value("Открытый"))
                .andExpect(jsonPath("$[0].lectureCount").value(3))
                .andExpect(jsonPath("$[0].groupCount").value(1))
                .andExpect(jsonPath("$[0].grade").isEmpty())
                .andExpect(jsonPath("$[1].published").value(false));
    }

    @Test
    void sessionDescribesUserAndItsTokenIsAccepted() throws Exception {
        var auth = user(STUDENT).authorities(new SimpleGrantedAuthority(Role.ROLE_STUDENT.name()));
        MockHttpSession session = new MockHttpSession();
        String body = mockMvc.perform(get("/api/session").session(session).with(auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(STUDENT))
                .andExpect(jsonPath("$.fullName").value("Студент"))
                .andExpect(jsonPath("$.role").value("ROLE_STUDENT"))
                .andReturn().getResponse().getContentAsString();

        String header = JsonPath.read(body, "$.csrf.headerName");
        String token = JsonPath.read(body, "$.csrf.token");
        mockMvc.perform(post("/api/subjects").session(session).with(auth)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/subjects").session(session).with(auth).header(header, token))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/logout").session(session).with(auth).param(JsonPath.read(body, "$.csrf.parameterName"), token))
                .andExpect(redirectedUrl("/login?logout"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/session", "/api/subjects"})
    void anonymousGetsUnauthorizedWithoutPage(String url) throws Exception {
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized()).andExpect(content().string(""));
    }

    @Test
    void closedSessionGetsUnauthorized() throws Exception {
        MockHttpSession session = new MockHttpSession();
        sessionRegistry.registerNewSession(session.getId(), "closed");
        sessionRegistry.getSessionInformation(session.getId()).expireNow();

        mockMvc.perform(get("/api/session").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void pageOpensReactAndRequiresLogin() throws Exception {
        getAs("/subjects", STUDENT, Role.ROLE_STUDENT).andExpect(forwardedUrl("/app/index.html"));
        getAs("/subjects/details/1", STUDENT, Role.ROLE_STUDENT).andExpect(forwardedUrl("/app/index.html"));
        getAs("/subjects/lab?id=1", STUDENT, Role.ROLE_STUDENT).andExpect(forwardedUrl("/app/index.html"));
        getAs("/subjects/details/abc", STUDENT, Role.ROLE_STUDENT).andExpect(status().isNotFound());
        mockMvc.perform(get("/subjects")).andExpect(redirectedUrl("/login"));
        mockMvc.perform(get("/app/index.html")).andExpect(status().isOk());
    }

    private ResultActions getAs(String url, String email, Role role) throws Exception {
        return mockMvc.perform(get(url).with(user(email).authorities(new SimpleGrantedAuthority(role.name()))));
    }

    private Subject createSubject(String title, ContentStatus status, User teacher, Group group) {
        Subject subject = persist(Subject.builder().title(title).status(status).assessmentType(AssessmentType.EXAM)
                .teachers(Set.of(teacher)).enrolledGroups(group == null ? Set.of() : Set.of(group)).build());
        sectionService.createDefaultSections(subject);
        return subject;
    }

    private void addLecture(Subject subject, ContentStatus status) {
        sectionService.placeItem(subject, null, CourseItemType.LECTURE, persist(lecture(subject, status)).getId());
    }

    private static Lecture lecture(Subject subject, ContentStatus status) {
        return Lecture.builder().title("Лекция").dateAdded(LocalDateTime.now()).status(status).subject(subject).build();
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }
}
