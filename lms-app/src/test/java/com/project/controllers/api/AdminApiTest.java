package com.project.controllers.api;

import com.project.models.CourseSection;
import com.project.models.Group;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
import com.project.models.enums.SubjectType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Учётные записи, группы и предметы администратора: списки, формы и отказы.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminApiTest {

    private static final String USERS = "/api/admin/users";
    private static final String GROUPS = "/api/admin/groups";
    private static final String SUBJECTS = "/api/admin/subjects";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private PasswordEncoder encoder;

    private Group group;
    private Group otherGroup;
    private User student;
    private User teacher;
    private User admin;
    private Subject subject;

    @BeforeEach
    void createRecords() {
        group = persist(Group.builder().groupName("АДМ-1").build());
        otherGroup = persist(Group.builder().groupName("АДМ-2").build());
        student = createUser("adm-student@test.com", "Админский Студент", Role.ROLE_STUDENT, group);
        teacher = createUser("adm-teacher@test.com", "Админский Учитель", Role.ROLE_TEACHER, null);
        admin = createUser("adm-admin@test.com", "Админ", Role.ROLE_ADMIN, null);
        subject = persist(Subject.builder().title("АДМ Сети").status(ContentStatus.PUBLISHED)
                .subjectType(SubjectType.STANDARD).assessmentType(AssessmentType.EXAM)
                .teachers(new HashSet<>(Set.of(teacher))).enrolledGroups(new HashSet<>(Set.of(group))).build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"STUDENT", "TEACHER", "DEANERY"})
    void othersAreDenied(String role) throws Exception {
        perform(get(USERS).param("role", "ROLE_STUDENT"), role).andExpect(status().isForbidden());
        perform(get(GROUPS), role).andExpect(status().isForbidden());
        perform(get(SUBJECTS), role).andExpect(status().isForbidden());
        perform(json(post(USERS), account("ROLE_DEANERY", "x@test.com", "password-1", "")), role)
                .andExpect(status().isForbidden());
        perform(delete(USERS + "/" + student.getId()), role).andExpect(status().isForbidden());
        perform(delete(SUBJECTS + "/" + subject.getId()), role).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"админский ст", "ADM-STUDENT@"})
    void usersAreFoundByNameAndEmail(String search) throws Exception {
        perform(get(USERS).param("role", "ROLE_STUDENT").param("search", search))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(student.getId()))
                .andExpect(jsonPath("$[0].groupName").value("АДМ-1"))
                .andExpect(jsonPath("$[0].subjects").isEmpty());
    }

    @Test
    void teacherListShowsSubjects() throws Exception {
        perform(get(USERS).param("role", "ROLE_TEACHER").param("search", "adm-"))
                .andExpect(jsonPath("$[*].subjects[*].title", contains("АДМ Сети")));
    }

    @Test
    void administratorAccountIsOutOfReach() throws Exception {
        String url = USERS + "/" + admin.getId();
        perform(get(USERS).param("role", "ROLE_ADMIN")).andExpect(status().isBadRequest());
        perform(get(url)).andExpect(status().isForbidden());
        perform(json(put(url), account("ROLE_ADMIN", "adm-admin@test.com", "password-1", ""))).andExpect(status().isForbidden());
        perform(json(put(url + "/blocked"), "{\"blocked\": true}")).andExpect(status().isForbidden());
        perform(delete(url)).andExpect(status().isForbidden());
        perform(json(post(USERS), account("ROLE_ADMIN", "adm-new@test.com", "password-1", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void accountsOfEveryRoleAreCreated() throws Exception {
        perform(json(post(USERS), account("ROLE_STUDENT", " adm-new1@test.com ", "password-1", ", \"groupId\": " + group.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("adm-new1@test.com"))
                .andExpect(jsonPath("$.groupName").value("АДМ-1"))
                .andExpect(jsonPath("$.password").doesNotExist());
        perform(json(post(USERS), account("ROLE_TEACHER", "adm-new2@test.com", "password-1",
                ", \"subjectIds\": [" + subject.getId() + "]")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subjects[0].title").value("АДМ Сети"));
        perform(json(post(USERS), account("ROLE_DEANERY", "adm-new3@test.com", "password-1", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_DEANERY"));

        assertThat(encoder.matches("password-1", findUser("adm-new1@test.com").getPassword())).isTrue();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "adm-new@test.com     | short      | Пароль должен быть",
            "adm-new@test.com     | ''         | Пароль обязателен",
            "не почта             | password-1 | Некорректный формат",
            "''                   | password-1 | Email обязателен"
    })
    void invalidAccountIsRejected(String email, String password, String reason) throws Exception {
        perform(json(post(USERS), account("ROLE_DEANERY", email, password, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString(reason)));
    }

    @Test
    void missingLinksAreRejected() throws Exception {
        perform(json(post(USERS), account("ROLE_STUDENT", "adm-new@test.com", "password-1", ", \"groupId\": -1")))
                .andExpect(status().isBadRequest());
        // Без списка предметов преподаватель потерял бы все.
        perform(json(put(USERS + "/" + teacher.getId()), account("ROLE_TEACHER", "adm-teacher@test.com", "", "")))
                .andExpect(status().isBadRequest());
        perform(json(put(USERS + "/" + teacher.getId()), account("ROLE_TEACHER", "adm-teacher@test.com", "", ", \"subjectIds\": [-1]")))
                .andExpect(status().isBadRequest());
        em.clear();
        assertThat(em.find(Subject.class, subject.getId()).getTeachers()).hasSize(1);
    }

    @Test
    void takenEmailIsRejectedOnCreationAndUpdate() throws Exception {
        perform(json(post(USERS), account("ROLE_DEANERY", "adm-student@test.com", "password-1", "")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Адрес почты уже занят."));
        perform(json(put(USERS + "/" + student.getId()), account("ROLE_STUDENT", "adm-teacher@test.com", "", "")))
                .andExpect(status().isConflict());
    }

    @Test
    void updateKeepsPasswordAndRole() throws Exception {
        String url = USERS + "/" + student.getId();
        perform(json(put(url), account("ROLE_STUDENT", "adm-student@test.com", "", ", \"groupId\": null")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Новое Имя"))
                .andExpect(jsonPath("$.groupId").value(nullValue()));
        assertThat(findUser("adm-student@test.com").getPassword()).isEqualTo("-");

        perform(json(put(url), account("ROLE_TEACHER", "adm-student@test.com", "", ", \"subjectIds\": []")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void userIsBlockedAndUnblocked() throws Exception {
        String url = USERS + "/" + student.getId() + "/blocked";
        perform(json(put(url), "{\"blocked\": true}")).andExpect(jsonPath("$.blocked").value(true));
        perform(json(put(url), "{\"blocked\": false}")).andExpect(jsonPath("$.blocked").value(false));
    }

    @Test
    void groupIsCreatedRenamedAndDeleted() throws Exception {
        perform(get(GROUPS).param("search", "адм-"))
                .andExpect(jsonPath("$[*].name", contains("АДМ-1", "АДМ-2")))
                .andExpect(jsonPath("$[*].studentCount", contains(1, 0)));

        // Студент переходит из прежней группы.
        perform(json(put(GROUPS + "/" + otherGroup.getId()), groupForm("АДМ-3", student.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("АДМ-3"))
                .andExpect(jsonPath("$.students[0].fullName").value("Админский Студент"));
        perform(get(GROUPS + "/" + group.getId())).andExpect(jsonPath("$.students").isEmpty());

        perform(json(post(GROUPS), groupForm(" АДМ-4 ", student.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("АДМ-4"))
                .andExpect(jsonPath("$.students.length()").value(1));

        perform(delete(GROUPS + "/" + group.getId())).andExpect(status().isNoContent());
        perform(get(GROUPS + "/" + group.getId())).andExpect(status().isNotFound());
        assertThat(em.find(Subject.class, subject.getId()).getEnrolledGroups()).isEmpty();
    }

    @Test
    void invalidGroupIsRejected() throws Exception {
        perform(json(post(GROUPS), groupForm(" ", student.getId()))).andExpect(status().isBadRequest());
        perform(json(post(GROUPS), groupForm("АДМ-1", student.getId()))).andExpect(status().isConflict());
        perform(json(put(GROUPS + "/" + otherGroup.getId()), groupForm("АДМ-1", student.getId()))).andExpect(status().isConflict());
        perform(json(post(GROUPS), groupForm("АДМ-5", teacher.getId()))).andExpect(status().isBadRequest());
        perform(json(put(GROUPS + "/" + group.getId()), "{\"name\": \"АДМ-1\"}")).andExpect(status().isBadRequest());
        perform(json(put(GROUPS + "/-1"), groupForm("АДМ-5", student.getId()))).andExpect(status().isNotFound());
        perform(delete(GROUPS + "/-1")).andExpect(status().isNotFound());
    }

    @Test
    void newSubjectIsHiddenAndHasSections() throws Exception {
        perform(json(post(SUBJECTS), subjectForm("АДМ Базы", "PRACTICE", "CREDIT", teacher.getId(), group.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.published").value(false))
                .andExpect(jsonPath("$.subjectType").value("PRACTICE"))
                .andExpect(jsonPath("$.teachers[0].fullName").value("Админский Учитель"))
                .andExpect(jsonPath("$.groups[0].name").value("АДМ-1"));
        assertThat(em.createQuery("select s from CourseSection s where s.subject.title = 'АДМ Базы'", CourseSection.class)
                .getResultList()).isNotEmpty();

        perform(get(SUBJECTS).param("search", "адм"))
                .andExpect(jsonPath("$[*].title", contains("АДМ Базы", "АДМ Сети")));
    }

    @Test
    void subjectUpdateKeepsPublication() throws Exception {
        perform(json(put(SUBJECTS + "/" + subject.getId()),
                subjectForm("АДМ Сети 2", "STANDARD", "CREDIT", teacher.getId(), otherGroup.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("АДМ Сети 2"))
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.groups[*].name", contains("АДМ-2")));
    }

    @Test
    void invalidSubjectIsRejected() throws Exception {
        String url = SUBJECTS + "/" + subject.getId();
        perform(json(put(url), subjectForm("", "STANDARD", "EXAM", teacher.getId(), group.getId())))
                .andExpect(status().isBadRequest());
        perform(json(put(url), subjectForm("Практика", "PRACTICE", "EXAM", teacher.getId(), group.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Экзамен")));
        perform(json(put(url), subjectForm("Сети", "STANDARD", "EXAM", student.getId(), group.getId())))
                .andExpect(status().isBadRequest());
        perform(json(put(url), subjectForm("Сети", "STANDARD", "EXAM", teacher.getId(), -1L)))
                .andExpect(status().isBadRequest());
        perform(json(put(url), "{\"title\": \"Сети\", \"teacherIds\": [], \"groupIds\": []}"))
                .andExpect(status().isBadRequest());
        perform(get(SUBJECTS + "/-1")).andExpect(status().isNotFound());
    }

    private static String account(String role, String email, String password, String more) {
        return """
                {"role": "%s", "fullName": "Новое Имя", "email": "%s", "password": "%s"%s}
                """.formatted(role, email, password, more);
    }

    private static String groupForm(String name, String studentId) {
        return "{\"name\": \"%s\", \"studentIds\": [\"%s\"]}".formatted(name, studentId);
    }

    private static String subjectForm(String title, String type, String assessment, String teacherId, Long groupId) {
        return """
                {"title": "%s", "subjectType": "%s", "assessmentType": "%s", "teacherIds": ["%s"], "groupIds": [%d]}
                """.formatted(title, type, assessment, teacherId, groupId);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return perform(request, "ADMIN");
    }

    /**
     * Контекст очищается, чтобы запрос, как на сервере, читал записи из базы.
     */
    private ResultActions perform(MockHttpServletRequestBuilder request, String role) throws Exception {
        em.flush();
        em.clear();
        return mockMvc.perform(request.with(csrf()).with(user("adm-admin@test.com").roles(role)));
    }

    private User findUser(String email) {
        em.flush();
        em.clear();
        List<User> users = em.createQuery("select u from User u where u.email = :email", User.class)
                .setParameter("email", email).getResultList();
        assertThat(users).hasSize(1);
        return users.getFirst();
    }

    private User createUser(String email, String name, Role role, Group userGroup) {
        return persist(User.builder().email(email).password("-").fullName(name).role(role).group(userGroup).build());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }
}
