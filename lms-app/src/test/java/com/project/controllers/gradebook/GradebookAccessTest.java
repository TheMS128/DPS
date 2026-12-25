package com.project.controllers.gradebook;

import com.project.models.Group;
import com.project.models.Subject;
import com.project.models.SubjectGrade;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ведомость: доступна преподавателю предмета и администратору, оценки — только записанным на предмет студентам.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GradebookAccessTest {

    private static final String OWNER = "grade-owner@test.com";
    private static final String STRANGER = "grade-stranger@test.com";
    private static final String ADMIN = "grade-admin@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    private Subject subject;
    private User student;
    private User outsider;
    private String gradebook;

    @BeforeEach
    void createCourse() {
        Group group = persist(Group.builder().groupName("GRADE-1").build());
        Group otherGroup = persist(Group.builder().groupName("GRADE-2").build());
        student = createUser("grade-student@test.com", "Записанный студент", Role.ROLE_STUDENT, group);
        outsider = createUser("grade-outsider@test.com", "Студент другой группы", Role.ROLE_STUDENT, otherGroup);
        User owner = createUser(OWNER, "Преподаватель", Role.ROLE_TEACHER, null);
        createUser(STRANGER, "Чужой", Role.ROLE_TEACHER, null);
        createUser(ADMIN, "Админ", Role.ROLE_ADMIN, null);
        subject = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED)
                .assessmentType(AssessmentType.EXAM).enrolledGroups(Set.of(group)).teachers(Set.of(owner)).build());
        gradebook = "/course-content/gradebook?subjectId=" + subject.getId();
        sync();
    }

    @Test
    void strangerHasNoAccess() throws Exception {
        perform(get(gradebook), STRANGER).andExpect(redirectedUrl("/access-denied"));
        perform(adjustRequest(student, "95"), STRANGER).andExpect(redirectedUrl("/access-denied"));
        assertThat(grades()).isEmpty();

        perform(adjustRequest(student, "95"), OWNER).andExpect(redirectedUrl(gradebook));
        perform(signRequest(student), STRANGER).andExpect(redirectedUrl("/access-denied"));
        assertThat(grades()).singleElement().extracting(SubjectGrade::getIsSigned).isEqualTo(false);
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void ownerAndAdminGradeStudent(String email) throws Exception {
        perform(get(gradebook), email).andExpect(status().isOk())
                .andExpect(content().string(containsString("Записанный студент")));
        perform(adjustRequest(student, "95"), email)
                .andExpect(redirectedUrl(gradebook)).andExpect(flash().attributeExists("successMessage"));
        perform(signRequest(student), email)
                .andExpect(redirectedUrl(gradebook)).andExpect(flash().attributeCount(0));

        SubjectGrade grade = grades().getFirst();
        assertThat(grade.getManualScore()).isEqualTo(95f);
        assertThat(grade.getIsSigned()).isTrue();
        assertThat(grade.getSignedByTeacher().getEmail()).isEqualTo(email);
    }

    @Test
    void studentOutsideOfCourseIsNotGraded() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(adjustRequest(outsider, "95"), signRequest(outsider))) {
            perform(request, OWNER).andExpect(redirectedUrl(gradebook))
                    .andExpect(flash().attribute("errorMessage", "Студент не записан на этот предмет."));
        }
        assertThat(grades()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.1", "100.1", "NaN", "Infinity"})
    void scoreOutOfRangeIsRejected(String score) throws Exception {
        perform(adjustRequest(student, score), OWNER).andExpect(redirectedUrl(gradebook))
                .andExpect(flash().attribute("errorMessage", "Итоговый балл должен быть от 0 до 100."));

        assertThat(grades()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "100"})
    void boundaryScoresAreAccepted(String score) throws Exception {
        perform(adjustRequest(student, score), OWNER).andExpect(flash().attributeExists("successMessage"));

        assertThat(grades()).singleElement().extracting(SubjectGrade::getManualScore).isEqualTo(Float.valueOf(score));
    }

    @Test
    void failingGradeIsNotSigned() throws Exception {
        perform(signRequest(student), OWNER).andExpect(redirectedUrl(gradebook))
                .andExpect(flash().attribute("errorMessage", containsString("Невозможно утвердить")));

        assertThat(grades()).isEmpty();
    }

    private MockHttpServletRequestBuilder adjustRequest(User target, String score) {
        return post("/course-content/gradebook/adjust").param("subjectId", subject.getId().toString())
                .param("studentId", target.getId()).param("manualScore", score).param("teacherComment", "За проект");
    }

    private MockHttpServletRequestBuilder signRequest(User target) {
        return post("/course-content/gradebook/sign").param("subjectId", subject.getId().toString())
                .param("studentId", target.getId());
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String email) throws Exception {
        Role role = email.equals(ADMIN) ? Role.ROLE_ADMIN : Role.ROLE_TEACHER;
        ResultActions result = mockMvc.perform(
                request.with(csrf()).with(user(email).authorities(new SimpleGrantedAuthority(role.name()))));
        // В работе у каждого запроса свой контекст Hibernate, а здесь он общий на весь тест.
        sync();
        return result;
    }

    private List<SubjectGrade> grades() {
        return em.createQuery("from SubjectGrade where subject.id = :id", SubjectGrade.class)
                .setParameter("id", subject.getId()).getResultList();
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
