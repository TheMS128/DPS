package com.project.controllers.api;

import com.jayway.jsonpath.JsonPath;
import com.project.models.Lecture;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.services.coursecontent.CourseSectionService;
import com.project.storage.FileStorage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Лекции через API меняет только преподаватель предмета или администратор, а форма сохраняется целиком.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LectureApiTest {

    private static final String OWNER = "lecture-api-owner@test.com";
    private static final String STRANGER = "lecture-api-stranger@test.com";
    private static final String ADMIN = "lecture-api-admin@test.com";
    private static final String STUDENT = "lecture-api-student@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    @MockitoBean
    private FileStorage fileStorage;

    private Subject subject;
    private Subject foreignSubject;

    @BeforeEach
    void createSubjects() throws Exception {
        when(fileStorage.store(anyString(), anyString(), any(), anyLong())).thenAnswer(call -> "key-" + call.getArgument(1));
        createUser(ADMIN, Role.ROLE_ADMIN);
        createUser(STUDENT, Role.ROLE_STUDENT);
        subject = createSubject(createUser(OWNER, Role.ROLE_TEACHER));
        foreignSubject = createSubject(createUser(STRANGER, Role.ROLE_TEACHER));
        sync();
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void ownerAndAdminCreateLecture(String email) throws Exception {
        perform(createForm(subject, true, "a.pdf").param("title", " Индексы "), email)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Индексы"))
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.subjectId").value(subject.getId()))
                .andExpect(jsonPath("$.sectionId").value(defaultSection()))
                .andExpect(jsonPath("$.files[*].name", contains("a.pdf")));
    }

    @Test
    void lectureIsHiddenByDefaultAndGoesToChosenSection() throws Exception {
        perform(createForm(subject, false, "a.pdf").param("title", "Лекция").param("sectionId", otherSection().toString()), OWNER)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.published").value(false))
                .andExpect(jsonPath("$.sectionId").value(otherSection()));
    }

    @ParameterizedTest
    @ValueSource(strings = {STRANGER, STUDENT})
    void othersAreDenied(String email) throws Exception {
        Long id = createLecture();

        perform(createForm(subject, false, "a.pdf").param("title", "Чужая"), email).andExpect(status().isForbidden());
        perform(get("/api/lectures/{id}", id), email).andExpect(status().isForbidden());
        perform(updateForm(id, false).param("title", "Чужая"), email).andExpect(status().isForbidden());
        perform(delete("/api/lectures/{id}", id), email).andExpect(status().isForbidden());

        assertThat(em.find(Lecture.class, id).getTitle()).isEqualTo("Лекция");
        verify(fileStorage, never()).delete(anyString());
    }

    @Test
    void badFormIsRejectedWithExplanation() throws Exception {
        perform(createForm(subject, false, "a.pdf").param("title", "  "), OWNER)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("название")));
        perform(createForm(subject, false, "a.pdf").param("title", "я".repeat(256)), OWNER)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("255")));
        perform(createForm(subject, false).param("title", "Без файлов"), OWNER)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("файл")));
        perform(createForm(subject, false, "a.exe").param("title", "Программа"), OWNER)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("a.exe")));

        verify(fileStorage, never()).store(anyString(), anyString(), any(), anyLong());
    }

    @Test
    void updateSavesWholeForm() throws Exception {
        Long id = createLecture();
        Long oldFile = em.find(Lecture.class, id).getAttachments().getFirst().getId();

        perform(updateForm(id, true, "b.pdf").param("title", "Транзакции")
                .param("sectionId", otherSection().toString()).param("removedFileIds", oldFile.toString()), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Транзакции"))
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.sectionId").value(otherSection()))
                .andExpect(jsonPath("$.files[*].name", contains("b.pdf")));

        sync();
        Lecture saved = em.find(Lecture.class, id);
        assertThat(saved.getStatus()).isEqualTo(ContentStatus.PUBLISHED);
        assertThat(saved.getAttachments()).hasSize(1);
        verify(fileStorage).delete("key-a.pdf");
    }

    @Test
    void updateWithoutSectionKeepsPlaceAndFiles() throws Exception {
        Long id = createLecture();

        perform(updateForm(id, false).param("title", "Новое название"), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sectionId").value(defaultSection()))
                .andExpect(jsonPath("$.files[*].name", contains("a.pdf")));
    }

    /**
     * Без этого поля форма неполная: иначе опубликованная лекция молча скрылась бы.
     */
    @Test
    void updateWithoutPublishedIsRejected() throws Exception {
        perform(multipart(HttpMethod.PUT, "/api/lectures/{id}", createLecture()).param("title", "Лекция"), OWNER)
                .andExpect(status().isBadRequest());
    }

    @Test
    void foreignSectionAndFileAreNotFound() throws Exception {
        Long id = createLecture();
        String ownFile = em.find(Lecture.class, id).getAttachments().getFirst().getId().toString();
        Long foreignSection = sectionService.getSections(em.find(Subject.class, foreignSubject.getId()), false).getFirst().id();

        perform(updateForm(id, false).param("title", "Лекция").param("sectionId", foreignSection.toString()), OWNER)
                .andExpect(status().isNotFound());
        perform(updateForm(id, false).param("title", "Лекция").param("removedFileIds", ownFile, "999999"), OWNER)
                .andExpect(status().isNotFound());
        verify(fileStorage, never()).delete(anyString());
    }

    @Test
    void deleteRemovesLectureItsPlaceAndFiles() throws Exception {
        Long id = createLecture();

        perform(delete("/api/lectures/{id}", id), OWNER).andExpect(status().isNoContent());

        sync();
        assertThat(em.find(Lecture.class, id)).isNull();
        assertThat(em.createQuery("select count(i) from CourseItem i where i.type = :type and i.itemId = :id", Long.class)
                .setParameter("type", CourseItemType.LECTURE).setParameter("id", id).getSingleResult()).isZero();
        verify(fileStorage).delete("key-a.pdf");
        perform(get("/api/lectures/{id}", id), OWNER).andExpect(status().isNotFound());
    }

    private Long createLecture() throws Exception {
        String body = perform(createForm(subject, false, "a.pdf").param("title", "Лекция"), OWNER)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        sync();
        return JsonPath.<Integer>read(body, "$.id").longValue();
    }

    private MockMultipartHttpServletRequestBuilder createForm(Subject target, boolean published, String... files) {
        return fill(multipart("/api/subjects/{id}/lectures", target.getId()), published, files);
    }

    private MockMultipartHttpServletRequestBuilder updateForm(Long id, boolean published, String... files) {
        return fill(multipart(HttpMethod.PUT, "/api/lectures/{id}", id), published, files);
    }

    private static MockMultipartHttpServletRequestBuilder fill(MockMultipartHttpServletRequestBuilder form,
                                                               boolean published,
                                                               String... files) {
        form.param("published", String.valueOf(published));
        for (String name : files) {
            form.file(new MockMultipartFile("files", name, null, new byte[]{1}));
        }
        return form;
    }

    private ResultActions perform(AbstractMockHttpServletRequestBuilder<?> request, String email) throws Exception {
        Role role = em.createQuery("select role from User where email = :email", Role.class)
                .setParameter("email", email).getSingleResult();
        return mockMvc.perform(request.with(csrf()).with(user(email).authorities(new SimpleGrantedAuthority(role.name()))));
    }

    private Integer defaultSection() {
        return sectionIds().getFirst().intValue();
    }

    private Integer otherSection() {
        return sectionIds().getLast().intValue();
    }

    private List<Long> sectionIds() {
        return em.createQuery("select id from CourseSection where subject.id = :id order by position", Long.class)
                .setParameter("id", subject.getId()).getResultList();
    }

    private User createUser(String email, Role role) {
        User created = User.builder().email(email).password("-").fullName("Имя").role(role).build();
        em.persist(created);
        return created;
    }

    private Subject createSubject(User teacher) {
        Subject created = Subject.builder().title("Базы данных").teachers(Set.of(teacher)).build();
        em.persist(created);
        sectionService.createDefaultSections(created);
        return created;
    }

    private void sync() {
        em.flush();
        em.clear();
    }
}
