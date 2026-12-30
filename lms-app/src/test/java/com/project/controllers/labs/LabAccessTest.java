package com.project.controllers.labs;

import com.project.models.Group;
import com.project.models.LabAttachment;
import com.project.models.LabSubmission;
import com.project.models.LabSubmissionFile;
import com.project.models.LabSubmissionVersion;
import com.project.models.LabWork;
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
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Права на лабораторные и сданные решения: работать с ними может преподаватель предмета и администратор.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LabAccessTest {

    private static final String STUDENT = "lab-student@test.com";
    private static final String OWNER = "lab-owner@test.com";
    private static final String STRANGER = "lab-stranger@test.com";
    private static final String ADMIN = "lab-admin@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    @MockitoBean
    private FileStorage fileStorage;

    private Subject subject;
    private LabWork lab;
    private LabWork strangerLab;
    private LabAttachment attachment;
    private LabSubmission submission;
    private LabSubmissionVersion version;
    private LabSubmissionFile file;

    @BeforeEach
    void createLabs() {
        when(fileStorage.load(anyString())).thenReturn(new ByteArrayResource("data".getBytes()));

        Group group = persist(Group.builder().groupName("LAB-1").build());
        User student = persist(User.builder().email(STUDENT).password("-").fullName("Студент")
                .role(Role.ROLE_STUDENT).group(group).build());
        persist(User.builder().email(ADMIN).password("-").fullName("Админ").role(Role.ROLE_ADMIN).build());
        subject = createSubject(OWNER);
        lab = createLab(subject);
        strangerLab = createLab(createSubject(STRANGER));
        attachment = lab.getAttachments().getFirst();

        submission = new LabSubmission();
        submission.setLabWork(lab);
        submission.setStudent(student);
        version = submission.addVersion(LocalDateTime.now(), false);
        file = LabSubmissionFile.builder().filePath("s").originalFileName("report.docx").version(version).build();
        version.getFiles().add(file);
        persist(submission);
        sync();
    }

    @Test
    void strangerCannotChangeLab() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                post("/course-content/lab/create").param("subjectId", id(subject.getId())).param("title", "Чужая"),
                // Подставленный в запрос свой предмет доступа не даёт.
                editRequest().param("subjectId", id(strangerLab.getSubject().getId())),
                post("/course-content/lab/change-mandatory").param("labId", id(lab.getId())).param("isMandatory", "false"),
                post("/course-content/lab/change-max-score").param("labId", id(lab.getId())).param("maxScore", "1"),
                post("/course-content/lab/change-status").param("id", id(lab.getId())).param("status", "HIDDEN"),
                deleteAttachmentRequest().param("labId", id(strangerLab.getId())),
                post("/course-content/lab/delete").param("id", id(lab.getId())))) {
            perform(request, STRANGER).andExpect(status().isForbidden());
        }
        perform(get("/course-content/lab/edit").param("id", id(lab.getId())), STRANGER)
                .andExpect(status().isForbidden());

        LabWork saved = em.find(LabWork.class, lab.getId());
        assertThat(saved.getTitle()).isEqualTo("Сокеты");
        assertThat(saved.getMaxScore()).isEqualTo(10);
        assertThat(saved.getIsMandatory()).isTrue();
        assertThat(saved.getStatus()).isEqualTo(ContentStatus.PUBLISHED);
        assertThat(saved.getAttachments()).hasSize(1);
        assertThat(em.find(Subject.class, subject.getId()).getLabWorks()).hasSize(1);
        verify(fileStorage, never()).delete(anyString());
    }

    @Test
    void strangerCannotSeeOrGradeSubmissions() throws Exception {
        perform(get("/api/labs/{id}/review", lab.getId()), STRANGER).andExpect(status().isForbidden());
        perform(downloadRequest(), STRANGER).andExpect(status().isForbidden()).andExpect(content().string(""));
        for (MockHttpServletRequestBuilder request : List.of(gradeRequest("5"),
                put("/api/labs/{id}/requirements", lab.getId()).contentType(MediaType.APPLICATION_JSON).content("{\"requirements\":[]}"),
                post("/api/lab-versions/{id}/draft", version.getId()),
                post("/api/lab-versions/{id}/draft/rejection", version.getId()))) {
            perform(request, STRANGER).andExpect(status().isForbidden());
        }

        assertThat(em.find(LabSubmission.class, submission.getId()).getScore()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void ownerAndAdminManageLab(String email) throws Exception {
        String list = "/course-content/labs?subjectId=" + subject.getId();

        perform(get("/course-content/lab/edit").param("id", id(lab.getId())), email)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/labs/lab/attachment/delete\"")));
        perform(editRequest().param("subjectId", id(subject.getId())), email).andExpect(redirectedUrl(list));
        perform(post("/course-content/lab/change-mandatory").param("labId", id(lab.getId())).param("isMandatory", "false"), email)
                .andExpect(redirectedUrl(list));
        perform(post("/course-content/lab/change-max-score").param("labId", id(lab.getId())).param("maxScore", "7"), email)
                .andExpect(redirectedUrl(list));
        perform(deleteAttachmentRequest(), email).andExpect(redirectedUrl("/course-content/lab/edit?id=" + lab.getId()));
        perform(post("/course-content/lab/create").param("subjectId", id(subject.getId())).param("title", "Вторая"), email)
                .andExpect(redirectedUrl(list));

        LabWork saved = em.find(LabWork.class, lab.getId());
        assertThat(saved.getTitle()).isEqualTo("Новое название");
        assertThat(saved.getMaxScore()).isEqualTo(7);
        assertThat(saved.getIsMandatory()).isFalse();
        assertThat(saved.getAttachments()).isEmpty();
        assertThat(em.find(Subject.class, subject.getId()).getLabWorks()).hasSize(2);
        sync();

        perform(post("/course-content/lab/delete").param("id", id(lab.getId())), email).andExpect(redirectedUrl(list));
        assertThat(em.find(LabWork.class, lab.getId())).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void ownerAndAdminGradeSubmission(String email) throws Exception {
        perform(get("/api/labs/{id}/review", lab.getId()), email).andExpect(status().isOk())
                .andExpect(jsonPath("$.submissions[0].versions[0].files[0].name").value("report.docx"));
        perform(downloadRequest(), email).andExpect(status().isOk()).andExpect(content().string("data"));
        perform(gradeRequest("5"), email).andExpect(status().isOk())
                .andExpect(jsonPath("$.submissions[0].versions[0].score").value(5));

        assertThat(em.find(LabSubmission.class, submission.getId()).getScore()).isEqualTo(5f);
    }

    @Test
    void timeIsSentWithZone() throws Exception {
        em.find(LabWork.class, lab.getId()).setDeadline(LocalDateTime.of(2027, 1, 25, 18, 0));
        sync();

        perform(get("/api/labs/{id}", lab.getId()), OWNER).andExpect(status().isOk())
                .andExpect(jsonPath("$.deadline").value(endsWith("Z")));
        perform(get("/api/labs/{id}/review", lab.getId()), OWNER).andExpect(status().isOk())
                .andExpect(jsonPath("$.submissions[0].versions[0].submissionTime").value(endsWith("Z")));
    }

    @Test
    void studentDownloadsOnlyOwnFiles() throws Exception {
        persist(User.builder().email("lab-other@test.com").password("-").fullName("Сосед").role(Role.ROLE_STUDENT)
                .group(em.createQuery("select u.group from User u where u.email = :email", Group.class)
                        .setParameter("email", STUDENT).getSingleResult()).build());
        sync();

        perform(downloadRequest(), STUDENT).andExpect(status().isOk()).andExpect(content().string("data"));
        perform(downloadRequest(), "lab-other@test.com").andExpect(status().isForbidden());
        perform(get("/labs/submission-file").param("fileId", "0"), STUDENT).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "10.5", "\"NaN\"", "1e99", "null"})
    void scoreOutOfRangeIsRejected(String score) throws Exception {
        perform(gradeRequest(score), OWNER).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("максимального балла")));

        assertThat(em.find(LabSubmission.class, submission.getId()).getScore()).isNull();
    }

    private MockHttpServletRequestBuilder editRequest() {
        return post("/course-content/lab/edit").param("id", id(lab.getId())).param("title", "Новое название").param("maxScore", "9");
    }

    private MockHttpServletRequestBuilder deleteAttachmentRequest() {
        return post("/labs/lab/attachment/delete").param("attachmentId", id(attachment.getId()));
    }

    private MockHttpServletRequestBuilder downloadRequest() {
        return get("/labs/submission-file").param("fileId", id(file.getId()));
    }

    private MockHttpServletRequestBuilder gradeRequest(String score) {
        return put("/api/lab-versions/{id}/grade", version.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"score\":" + score + ",\"comment\":null,\"fromDraft\":false}");
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String email) throws Exception {
        Role role = email.equals(ADMIN) ? Role.ROLE_ADMIN : Role.ROLE_TEACHER;
        ResultActions result = mockMvc.perform(
                request.with(csrf()).with(user(email).authorities(new SimpleGrantedAuthority(role.name()))));
        // В работе у каждого запроса свой контекст Hibernate, а здесь он общий на весь тест.
        sync();
        return result;
    }

    private Subject createSubject(String teacherEmail) {
        User teacher = persist(User.builder().email(teacherEmail).password("-").fullName("Преподаватель")
                .role(Role.ROLE_TEACHER).build());
        Subject created = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED).teachers(Set.of(teacher)).build());
        sectionService.createDefaultSections(created);
        return created;
    }

    private LabWork createLab(Subject owner) {
        LabWork created = LabWork.builder().title("Сокеты").description("Напишите сервер").maxScore(10)
                .status(ContentStatus.PUBLISHED).subject(owner).build();
        created.getAttachments().add(LabAttachment.builder()
                .filePath("a").originalFileName("task.pdf").labWork(created).build());
        persist(created);
        sectionService.placeItem(owner, null, CourseItemType.LAB, created.getId());
        return created;
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    private void sync() {
        em.flush();
        em.clear();
    }

    private static String id(Long value) {
        return value.toString();
    }
}
