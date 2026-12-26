package com.project.controllers.labs;

import com.project.models.Group;
import com.project.models.LabSubmission;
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

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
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

/**
 * Замена файлов решения: до оценки свободно, после — только с разрешения преподавателя.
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
    void filesCanBeReplacedBeforeGrading() throws Exception {
        submit("first.docx").andExpect(flash().attributeExists("successMessage"));
        submit("second.docx").andExpect(flash().attributeExists("successMessage"));

        expectSubmission("second.docx", null, false);
        verify(fileStorage).delete("key-first.docx");
    }

    @Test
    void gradedFilesCannotBeReplacedByDefault() throws Exception {
        submit("first.docx");
        grade();

        submit("second.docx").andExpect(flash().attribute("errorMessage", containsString("уже оценена")));

        expectSubmission("first.docx", 8f, false);
        verify(fileStorage, never()).delete(anyString());
        verify(fileStorage, never()).store(anyString(), eq("second.docx"), any(), anyLong());
        studentPage().andExpect(content().string(not(containsString("labSubmitForm"))));
    }

    @Test
    void teacherCanAllowChangesAndSeesThem() throws Exception {
        submit("first.docx");
        grade();
        saveLab(true);
        studentPage().andExpect(content().string(containsString("labSubmitForm")));

        submit("second.docx").andExpect(flash().attributeExists("successMessage"));

        expectSubmission("second.docx", 8f, true);
        submissionsPage().andExpect(content().string(containsString(MARK)));

        grade();
        expectSubmission("second.docx", 8f, false);
        submissionsPage().andExpect(content().string(not(containsString(MARK))));

        saveLab(false);
        submit("third.docx").andExpect(flash().attributeExists("errorMessage"));
        expectSubmission("second.docx", 8f, false);
    }

    private void expectSubmission(String file, Float score, boolean changed) {
        LabSubmission submission = em.createQuery("from LabSubmission", LabSubmission.class).getSingleResult();
        assertThat(submission.getFiles()).extracting("originalFileName").containsExactly(file);
        assertThat(submission.getScore()).isEqualTo(score);
        assertThat(submission.isChangedAfterGrading()).isEqualTo(changed);
        em.clear();
    }

    private ResultActions submit(String file) throws Exception {
        return perform(multipart("/labs/submit")
                .file(new MockMultipartFile("files", file, "application/octet-stream", new byte[]{1}))
                .param("labId", lab.getId().toString()).with(csrf()).with(as(STUDENT, Role.ROLE_STUDENT)));
    }

    private void grade() throws Exception {
        Long id = em.createQuery("select id from LabSubmission", Long.class).getSingleResult();
        perform(post("/labs/grade").param("submissionId", id.toString()).param("score", "8")
                .with(csrf()).with(teacher()));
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
        return perform(get("/subjects/lab").param("id", lab.getId().toString()).with(as(STUDENT, Role.ROLE_STUDENT)));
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
