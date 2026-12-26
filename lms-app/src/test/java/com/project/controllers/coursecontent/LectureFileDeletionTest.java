package com.project.controllers.coursecontent;

import com.project.models.Lecture;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.storage.FileStorage;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Файл лекции удаляет только преподаватель её курса или администратор, остальные файлы остаются.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LectureFileDeletionTest {

    private static final String OWNER = "lecture-owner@test.com";
    private static final String STRANGER = "lecture-stranger@test.com";
    private static final String ADMIN = "lecture-admin@test.com";
    private static final String STUDENT = "lecture-student@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @MockitoBean
    private FileStorage fileStorage;

    private Lecture lecture;
    private Lecture foreignLecture;
    private LectureAttachment first;
    private LectureAttachment second;

    @BeforeEach
    void createLectures() {
        createUser(ADMIN, Role.ROLE_ADMIN);
        createUser(STUDENT, Role.ROLE_STUDENT);
        lecture = createLecture(createUser(OWNER, Role.ROLE_TEACHER));
        foreignLecture = createLecture(createUser(STRANGER, Role.ROLE_TEACHER));
        first = createFile("first");
        second = createFile("second");
        sync();
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void ownerAndAdminDeleteOneFile(String email) throws Exception {
        delete(email, lecture).andExpect(redirectedUrl("/course-content/lecture/edit?id=" + lecture.getId()));

        assertThat(fileIds()).containsExactly(first.getId());
        verify(fileStorage).delete("second");
        verifyNoMoreInteractions(fileStorage);
    }

    @ParameterizedTest
    @ValueSource(strings = {STRANGER, STUDENT})
    void othersAreDenied(String email) throws Exception {
        delete(email, lecture).andExpect(status().isForbidden());

        assertNothingDeleted();
    }

    @Test
    void fileIsNotDeletedThroughOtherLecture() throws Exception {
        delete(STRANGER, foreignLecture).andExpect(status().isNotFound());

        assertNothingDeleted();
    }

    private void assertNothingDeleted() {
        assertThat(fileIds()).containsExactlyInAnyOrder(first.getId(), second.getId());
        verifyNoInteractions(fileStorage);
    }

    private ResultActions delete(String email, Lecture target) throws Exception {
        Role role = em.createQuery("select role from User where email = :email", Role.class)
                .setParameter("email", email).getSingleResult();
        ResultActions result = mockMvc.perform(post("/course-content/lecture/delete-file")
                .param("fileId", second.getId().toString())
                .param("lectureId", target.getId().toString())
                .with(csrf())
                .with(user(email).authorities(new SimpleGrantedAuthority(role.name()))));
        sync();
        return result;
    }

    private List<Long> fileIds() {
        return em.createQuery("select id from LectureAttachment", Long.class).getResultList();
    }

    private User createUser(String email, Role role) {
        User created = User.builder().email(email).password("-").fullName("Имя").role(role).build();
        em.persist(created);
        return created;
    }

    private Lecture createLecture(User teacher) {
        Subject subject = Subject.builder().title("Сети").teachers(Set.of(teacher)).build();
        em.persist(subject);
        Lecture created = Lecture.builder().title("Лекция").subject(subject).build();
        em.persist(created);
        return created;
    }

    private LectureAttachment createFile(String key) {
        LectureAttachment created = LectureAttachment.builder().originalFileName(key + ".pdf").filePath(key).lecture(lecture).build();
        em.persist(created);
        return created;
    }

    private void sync() {
        em.flush();
        em.clear();
    }
}
