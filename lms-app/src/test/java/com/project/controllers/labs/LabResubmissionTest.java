package com.project.controllers.labs;

import com.project.models.Group;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Версии решения: до оценки студент отправляет их свободно, после — только с разрешения преподавателя.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LabResubmissionTest {

    private static final String STUDENT = "resubmit-student@test.com";
    private static final String TEACHER = "resubmit-teacher@test.com";
    private static final String MARK = "Изменена после оценки";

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

    @BeforeEach
    void createLab() {
        when(fileStorage.store(anyString(), anyString(), any(), anyLong())).thenAnswer(call -> "key-" + call.getArgument(1));

        Group group = persist(Group.builder().groupName("RESUBMIT-1").build());
        persist(User.builder().email(STUDENT).password("-").fullName("Студент").role(Role.ROLE_STUDENT).group(group).build());
        User teacher = persist(User.builder().email(TEACHER).password("-").fullName("Преподаватель")
                .role(Role.ROLE_TEACHER).build());
        subject = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED)
                .enrolledGroups(Set.of(group)).teachers(Set.of(teacher)).build());
        lab = persist(LabWork.builder().title("Лабораторная").maxScore(10)
                .status(ContentStatus.PUBLISHED).subject(subject).build());
        sectionService.placeItem(subject, null, CourseItemType.LAB, lab.getId());
        sync();
    }

    @Test
    void everySubmissionBecomesNewVersion() throws Exception {
        submit("first.docx").andExpect(status().isOk());
        submit("second.docx").andExpect(status().isOk())
                .andExpect(jsonPath("$.versions[*].number").value(contains(2, 1)))
                .andExpect(jsonPath("$.versions[*].files[0].name").value(contains("second.docx", "first.docx")));

        verify(fileStorage, never()).delete(anyString());
        assertThat(versions()).hasSize(2);
    }

    @Test
    void gradedLabRejectsNewVersionByDefault() throws Exception {
        submit("first.docx");
        grade(1, "8");

        submit("second.docx").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("уже оценена")));

        assertThat(versions()).hasSize(1);
        verify(fileStorage, never()).store(anyString(), eq("second.docx"), any(), anyLong());
        studentPage().andExpect(jsonPath("$.canSubmit").value(false)).andExpect(jsonPath("$.score").value(8));
    }

    @Test
    void eachVersionKeepsItsGrade() throws Exception {
        submit("first.docx");
        grade(1, "8");
        saveLab(true);

        submit("second.docx").andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(8))
                .andExpect(jsonPath("$.versions[0].score").isEmpty())
                .andExpect(jsonPath("$.versions[1].score").value(8));
        submissionsPage().andExpect(content().string(containsString(MARK)))
                .andExpect(content().string(containsString("first.docx")));

        grade(2, "5");
        studentPage().andExpect(jsonPath("$.score").value(5))
                .andExpect(jsonPath("$.versions[1].score").value(8))
                .andExpect(jsonPath("$.versions[1].teacherComment").value("Комментарий 1"));
        submissionsPage().andExpect(content().string(not(containsString(MARK))));

        saveLab(false);
        submit("third.docx").andExpect(status().isConflict());
    }

    @Test
    void olderVersionIsNotGradedAfterNewer() throws Exception {
        submit("first.docx");
        submit("second.docx");
        grade(2, "7");

        grade(1, "9").andExpect(flash().attribute("errorMessage", containsString("более новая")));

        assertThat(versions()).extracting(LabSubmissionVersion::getScore).containsExactly(null, 7f);
    }

    @Test
    void emptyFilesAreRejected() throws Exception {
        perform(multipart("/api/labs/{id}/submissions", lab.getId())
                .file(new MockMultipartFile("files", "empty.docx", null, new byte[0]))
                .with(csrf()).with(as(STUDENT, Role.ROLE_STUDENT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Прикрепите хотя бы один файл."));

        assertThat(versions()).isEmpty();
    }

    private List<LabSubmissionVersion> versions() {
        return em.createQuery("from LabSubmissionVersion order by number", LabSubmissionVersion.class).getResultList();
    }

    private ResultActions submit(String file) throws Exception {
        return perform(multipart("/api/labs/{id}/submissions", lab.getId())
                .file(new MockMultipartFile("files", file, "application/octet-stream", new byte[]{1}))
                .with(csrf()).with(as(STUDENT, Role.ROLE_STUDENT)));
    }

    private ResultActions grade(int number, String score) throws Exception {
        Long id = versions().get(number - 1).getId();
        em.clear();
        return perform(post("/labs/grade").param("versionId", id.toString()).param("score", score)
                .param("teacherComment", "Комментарий " + number).with(csrf()).with(teacher()));
    }

    private void saveLab(boolean allowed) throws Exception {
        var form = multipart("/course-content/lab/edit").param("id", lab.getId().toString())
                .param("subjectId", subject.getId().toString()).param("title", "Лабораторная").param("maxScore", "10")
                .param("_allowChangesAfterGrading", "on");
        if (allowed) {
            form.param("allowChangesAfterGrading", "true");
        }
        perform(form.with(csrf()).with(teacher()));
        assertThat(em.find(LabWork.class, lab.getId()).isAllowChangesAfterGrading()).isEqualTo(allowed);
        em.clear();
    }

    private ResultActions studentPage() throws Exception {
        return perform(get("/api/labs/{id}", lab.getId()).with(as(STUDENT, Role.ROLE_STUDENT)));
    }

    private ResultActions submissionsPage() throws Exception {
        return perform(get("/labs/{id}/submissions", lab.getId()).with(teacher()));
    }

    private ResultActions perform(RequestBuilder request) throws Exception {
        ResultActions result = mockMvc.perform(request);
        sync();
        return result;
    }

    private static RequestPostProcessor teacher() {
        return as(TEACHER, Role.ROLE_TEACHER);
    }

    private static RequestPostProcessor as(String email, Role role) {
        return user(email).authorities(new SimpleGrantedAuthority(role.name()));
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
