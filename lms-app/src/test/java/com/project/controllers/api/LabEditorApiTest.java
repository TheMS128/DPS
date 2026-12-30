package com.project.controllers.api;

import com.jayway.jsonpath.JsonPath;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.User;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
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
 * Лабораторные через API меняет только преподаватель предмета или администратор, а форма сохраняется целиком.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LabEditorApiTest {

    private static final String OWNER = "lab-api-owner@test.com";
    private static final String STRANGER = "lab-api-stranger@test.com";
    private static final String ADMIN = "lab-api-admin@test.com";
    private static final String STUDENT = "lab-api-student@test.com";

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
    void ownerAndAdminCreateLab(String email) throws Exception {
        perform(createForm(subject, true, "a.pdf").param("title", " Нормализация ").param("description", "Задание")
                .param("maxScore", "40").param("deadline", "2027-01-15T15:00:00Z"), email)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Нормализация"))
                .andExpect(jsonPath("$.description").value("Задание"))
                .andExpect(jsonPath("$.deadline").value("2027-01-15T15:00:00Z"))
                .andExpect(jsonPath("$.maxScore").value(40))
                .andExpect(jsonPath("$.mandatory").value(true))
                .andExpect(jsonPath("$.allowChangesAfterGrading").value(false))
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.sectionId").value(defaultSection()))
                .andExpect(jsonPath("$.files[*].name", contains("a.pdf")));
    }

    @ParameterizedTest
    @ValueSource(strings = {STRANGER, STUDENT})
    void othersAreDenied(String email) throws Exception {
        Long id = createLab();

        perform(createForm(subject, false).param("title", "Чужая").param("maxScore", "1"), email).andExpect(status().isForbidden());
        perform(get("/api/labs/{id}/settings", id), email).andExpect(status().isForbidden());
        perform(updateForm(id, false).param("title", "Чужая").param("maxScore", "1"), email).andExpect(status().isForbidden());
        perform(delete("/api/labs/{id}", id), email).andExpect(status().isForbidden());

        assertThat(em.find(LabWork.class, id).getTitle()).isEqualTo("Работа");
        verify(fileStorage, never()).delete(anyString());
    }

    @Test
    void badFormIsRejectedWithExplanation() throws Exception {
        perform(createForm(subject, false).param("title", " ").param("maxScore", "40"), OWNER)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("название")));
        for (String maxScore : List.of("", "0", "1001")) {
            perform(createForm(subject, false).param("title", "Работа").param("maxScore", maxScore), OWNER)
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("от 1 до 1000")));
        }
        perform(createForm(subject, false, "a.exe").param("title", "Работа").param("maxScore", "40"), OWNER)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("a.exe")));

        verify(fileStorage, never()).store(anyString(), anyString(), any(), anyLong());
    }

    @Test
    void updateSavesWholeForm() throws Exception {
        Long id = createLab();

        perform(updateForm(id, true, "b.pdf").param("title", "Индексы").param("maxScore", "30").param("deadline", "")
                .param("sectionId", otherSection().toString()).param("removedFileIds", fileId(id)), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Индексы"))
                .andExpect(jsonPath("$.maxScore").value(30))
                .andExpect(jsonPath("$.deadline").value(nullValue()))
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.sectionId").value(otherSection()));

        sync();
        perform(get("/api/labs/{id}/settings", id), OWNER).andExpect(jsonPath("$.files[*].name", contains("b.pdf")));
        verify(fileStorage).delete("key-a.pdf");
    }

    /**
     * Отказ не должен стереть файл: из хранилища его не вернуть.
     */
    @Test
    void rejectedUpdateKeepsFiles() throws Exception {
        Long id = createLab();
        String file = fileId(id);
        Long foreignSection = sectionService.getSections(em.find(Subject.class, foreignSubject.getId()), false).getFirst().id();

        perform(updateForm(id, true).param("title", "Работа").param("maxScore", "40").param("removedFileIds", file), OWNER)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("без описания")));
        perform(updateForm(id, false).param("title", "Работа").param("maxScore", "40")
                .param("removedFileIds", file, "999999"), OWNER).andExpect(status().isNotFound());
        perform(updateForm(id, false).param("title", "Работа").param("maxScore", "40").param("removedFileIds", file)
                .param("sectionId", foreignSection.toString()), OWNER).andExpect(status().isNotFound());

        verify(fileStorage, never()).delete(anyString());
    }

    @Test
    void labWithSubmissionsKeepsGradesAndIsNotDeleted() throws Exception {
        Long id = createLab();
        LabSubmission submission = LabSubmission.builder().labWork(em.find(LabWork.class, id))
                .student(em.createQuery("from User where email = :email", User.class).setParameter("email", STUDENT).getSingleResult())
                .build();
        submission.addVersion(LocalDateTime.now(), false).setScore(35f);
        em.persist(submission);
        sync();

        perform(updateForm(id, false).param("title", "Работа").param("maxScore", "34"), OWNER)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("выставленных оценок")));
        perform(updateForm(id, false).param("title", "Работа").param("maxScore", "35"), OWNER).andExpect(status().isOk());
        perform(delete("/api/labs/{id}", id), OWNER)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("скрыть")));

        sync();
        assertThat(em.find(LabSubmission.class, submission.getId()).getVersions()).hasSize(1);
        verify(fileStorage, never()).delete(anyString());
    }

    @Test
    void deleteRemovesLabItsPlaceAndFiles() throws Exception {
        Long id = createLab();

        perform(delete("/api/labs/{id}", id), OWNER).andExpect(status().isNoContent());

        sync();
        assertThat(em.find(LabWork.class, id)).isNull();
        assertThat(em.createQuery("select count(i) from CourseItem i where i.type = :type and i.itemId = :id", Long.class)
                .setParameter("type", CourseItemType.LAB).setParameter("id", id).getSingleResult()).isZero();
        verify(fileStorage).delete("key-a.pdf");
        perform(get("/api/labs/{id}/settings", id), OWNER).andExpect(status().isNotFound());
    }

    private String fileId(Long labId) {
        return em.find(LabWork.class, labId).getAttachments().getFirst().getId().toString();
    }

    private Long createLab() throws Exception {
        String body = perform(createForm(subject, false, "a.pdf").param("title", "Работа").param("maxScore", "40"), OWNER)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        sync();
        return JsonPath.<Integer>read(body, "$.id").longValue();
    }

    private MockMultipartHttpServletRequestBuilder createForm(Subject target, boolean published, String... files) {
        return fill(multipart("/api/subjects/{id}/labs", target.getId()), published, files);
    }

    private MockMultipartHttpServletRequestBuilder updateForm(Long id, boolean published, String... files) {
        return fill(multipart(HttpMethod.PUT, "/api/labs/{id}/settings", id), published, files);
    }

    private static MockMultipartHttpServletRequestBuilder fill(MockMultipartHttpServletRequestBuilder form,
                                                               boolean published,
                                                               String... files) {
        form.param("published", String.valueOf(published)).param("mandatory", "true").param("allowChangesAfterGrading", "false");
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
        return em.createQuery("select id from CourseSection where subject.id = :id and title = :title", Long.class)
                .setParameter("id", subject.getId()).setParameter("title", CourseItemType.LAB.getDefaultSectionTitle())
                .getSingleResult().intValue();
    }

    private Integer otherSection() {
        return sectionIds().getFirst().intValue();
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
