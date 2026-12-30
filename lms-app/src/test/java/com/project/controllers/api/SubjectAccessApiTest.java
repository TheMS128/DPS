package com.project.controllers.api;

import com.project.models.Group;
import com.project.models.LabWork;
import com.project.models.Lecture;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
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

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Публикует предмет и назначает группы только его преподаватель или администратор.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SubjectAccessApiTest {

    private static final String OWNER = "access-owner@test.com";
    private static final String STRANGER = "access-stranger@test.com";
    private static final String ADMIN = "access-admin@test.com";
    private static final String STUDENT = "access-student@test.com";
    private static final String DEANERY = "access-deanery@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    private Subject subject;
    private Group first;
    private Group second;

    @BeforeEach
    void createSubject() {
        createUser(ADMIN, Role.ROLE_ADMIN);
        createUser(STUDENT, Role.ROLE_STUDENT);
        createUser(DEANERY, Role.ROLE_DEANERY);
        createUser(STRANGER, Role.ROLE_TEACHER);
        first = createGroup("ДОСТУП-1");
        second = createGroup("ДОСТУП-2");
        subject = Subject.builder().title("Базы данных").teachers(Set.of(createUser(OWNER, Role.ROLE_TEACHER)))
                .enrolledGroups(Set.of(first)).build();
        em.persist(subject);
        sync();
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void ownerAndAdminSeeProblemsAndGroups(String email) throws Exception {
        perform(get(url("access")), email)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subjectTitle").value("Базы данных"))
                .andExpect(jsonPath("$.published").value(false))
                .andExpect(jsonPath("$.problems", hasSize(3)))
                .andExpect(jsonPath(enrolled(first)).value(true))
                .andExpect(jsonPath(enrolled(second)).value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {STRANGER, STUDENT, DEANERY})
    void othersAreDenied(String email) throws Exception {
        perform(get(url("access")), email).andExpect(status().isForbidden());
        perform(json("status", "{\"published\": false}"), email).andExpect(status().isForbidden());
        perform(json("groups", "{\"groupIds\": []}"), email).andExpect(status().isForbidden());

        assertThat(em.find(Subject.class, subject.getId()).getEnrolledGroups()).hasSize(1);
    }

    @Test
    void unfinishedSubjectIsNotPublished() throws Exception {
        perform(json("status", "{\"published\": true}"), OWNER)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("минимум одну лекцию")));

        assertThat(savedStatus()).isEqualTo(ContentStatus.HIDDEN);
    }

    @Test
    void readySubjectIsPublishedAndHidden() throws Exception {
        fillSubject();

        perform(json("status", "{\"published\": true}"), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.problems", empty()));
        assertThat(savedStatus()).isEqualTo(ContentStatus.PUBLISHED);

        perform(json("status", "{\"published\": false}"), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(false));
        assertThat(savedStatus()).isEqualTo(ContentStatus.HIDDEN);
    }

    @Test
    void groupsAreReplaced() throws Exception {
        perform(json("groups", "{\"groupIds\": [" + second.getId() + "]}"), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath(enrolled(first)).value(false))
                .andExpect(jsonPath(enrolled(second)).value(true));

        perform(json("groups", "{\"groupIds\": []}"), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups[?(@.enrolled == true)]", empty()));
    }

    /**
     * Группу могли удалить, пока форма была открыта: остальные всё равно назначаются.
     */
    @Test
    void deletedGroupIsSkipped() throws Exception {
        perform(json("groups", "{\"groupIds\": [999999, " + second.getId() + "]}"), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups[?(@.enrolled == true)]", hasSize(1)));
    }

    @Test
    void incompleteRequestsChangeNothing() throws Exception {
        perform(json("groups", "{}"), OWNER).andExpect(status().isBadRequest());
        perform(json("status", "{}"), OWNER).andExpect(status().isBadRequest());

        assertThat(em.find(Subject.class, subject.getId()).getEnrolledGroups()).hasSize(1);
    }

    @Test
    void missingSubjectIsNotFound() throws Exception {
        perform(get("/api/subjects/999999/access"), ADMIN).andExpect(status().isNotFound());
    }

    private static String enrolled(Group group) {
        return "$.groups[?(@.id == " + group.getId() + ")].enrolled";
    }

    private String url(String part) {
        return "/api/subjects/" + subject.getId() + "/" + part;
    }

    private MockHttpServletRequestBuilder json(String part, String body) {
        return put(url(part)).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String email) throws Exception {
        Role role = em.createQuery("select role from User where email = :email", Role.class)
                .setParameter("email", email).getSingleResult();
        ResultActions result = mockMvc.perform(request.with(csrf())
                .with(user(email).authorities(new SimpleGrantedAuthority(role.name()))));
        sync();
        return result;
    }

    private ContentStatus savedStatus() {
        return em.find(Subject.class, subject.getId()).getStatus();
    }

    /** Лекция, необязательный тест и обязательная работа на все 100 баллов. */
    private void fillSubject() {
        Subject target = em.find(Subject.class, subject.getId());
        em.persist(Lecture.builder().title("Лекция").subject(target).build());
        em.persist(com.project.models.Test.builder().title("Тест").subject(target).isMandatory(false).build());
        em.persist(LabWork.builder().title("Работа").description("Задание").maxScore(100).isMandatory(true)
                .subject(target).build());
        sync();
    }

    private User createUser(String email, Role role) {
        User created = User.builder().email(email).password("-").fullName("Имя").role(role).build();
        em.persist(created);
        return created;
    }

    private Group createGroup(String name) {
        Group created = Group.builder().groupName(name).build();
        em.persist(created);
        return created;
    }

    private void sync() {
        em.flush();
        em.clear();
    }
}
