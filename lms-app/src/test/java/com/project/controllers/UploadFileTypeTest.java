package com.project.controllers;

import com.project.models.LabAttachment;
import com.project.models.LabWork;
import com.project.models.Lecture;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Во всех местах загрузки файл неподходящего типа отклоняется вместе с остальными файлами формы.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UploadFileTypeTest {

    private static final String REJECTED = "не принимаются: setup.exe.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @MockitoBean
    private FileStorage fileStorage;

    private String subjectId;
    private String labId;
    private String lectureId;

    @BeforeEach
    void createCourse() {
        when(fileStorage.store(anyString(), anyString(), any(), anyLong())).thenReturn("key");
        em.persist(User.builder().email("types@test.com").password("-").fullName("Админ").role(Role.ROLE_ADMIN).build());
        Subject subject = Subject.builder().title("Сети").build();
        em.persist(subject);
        LabWork lab = LabWork.builder().title("Лабораторная").subject(subject).build();
        em.persist(lab);
        em.persist(LabAttachment.builder().filePath("k1").originalFileName("методичка.pdf").labWork(lab).build());
        Lecture lecture = Lecture.builder().title("Лекция").subject(subject).status(ContentStatus.HIDDEN)
                .dateAdded(LocalDateTime.now()).build();
        em.persist(lecture);
        em.persist(LectureAttachment.builder().filePath("k2").originalFileName("конспект.pdf").lecture(lecture).build());
        subjectId = subject.getId().toString();
        labId = lab.getId().toString();
        lectureId = lecture.getId().toString();
        em.flush();
        em.clear();
    }

    @Test
    void submissionWithWrongTypeIsRejected() throws Exception {
        upload("/api/labs/" + labId + "/submissions", "files", "setup.exe")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(containsString(REJECTED)));

        verifyNothingStored();
        assertThat(count("LabSubmission")).isZero();
    }

    @Test
    void labWithWrongTypeIsNotCreated() throws Exception {
        upload("/course-content/lab/create", "newAttachments", "setup.exe",
                "subjectId", subjectId, "title", "Новая", "maxScore", "10")
                .andExpect(status().isOk()).andExpect(content().string(containsString(REJECTED)));

        verifyNothingStored();
        assertThat(count("LabWork")).isOne();
    }

    @Test
    void labIsNotChangedByWrongType() throws Exception {
        upload("/course-content/lab/edit", "newAttachments", "setup.exe",
                "id", labId, "subjectId", subjectId, "title", "Новая", "maxScore", "10")
                .andExpect(status().isOk()).andExpect(content().string(containsString(REJECTED)))
                .andExpect(content().string(containsString("методичка.pdf")));

        verifyNothingStored();
    }

    @Test
    void lectureWithWrongTypeIsNotCreated() throws Exception {
        upload("/course-content/lecture/create", "newFiles", "setup.exe", "subjectId", subjectId, "title", "Новая")
                .andExpect(status().isOk()).andExpect(content().string(containsString(REJECTED)));

        verifyNothingStored();
        assertThat(count("Lecture")).isOne();
    }

    @Test
    void lectureIsNotChangedByWrongType() throws Exception {
        upload("/course-content/lecture/edit", "newFiles", "setup.exe",
                "id", lectureId, "subjectId", subjectId, "title", "Новая", "status", "HIDDEN")
                .andExpect(status().isOk()).andExpect(content().string(containsString(REJECTED)))
                .andExpect(content().string(containsString("конспект.pdf")));

        verifyNothingStored();
    }

    @Test
    void sourceCodeAndDiagramsAreAccepted() throws Exception {
        for (String name : new String[]{"Main.java", "схема.drawio", "project.zip", "слайды.ppt"}) {
            upload("/api/labs/" + labId + "/submissions", "files", name).andExpect(status().isOk());
        }
    }

    @Test
    void formsOfferOnlyAllowedTypes() throws Exception {
        for (String url : new String[]{"/course-content/lab/create?subjectId=" + subjectId, "/course-content/lab/edit?id=" + labId,
            "/course-content/lecture/create?subjectId=" + subjectId, "/course-content/lecture/edit?id=" + lectureId}) {
            mockMvc.perform(get(url).with(admin())).andExpect(status().isOk())
                    .andExpect(content().string(containsString("accept=\".pdf,.doc,")));
        }
        mockMvc.perform(get("/api/labs/{id}", labId).with(admin()))
                .andExpect(jsonPath("$.accept").value(startsWith(".pdf,.doc,")));
    }

    /**
     * Отправляет подходящий файл и файл с заданным именем.
     */
    private ResultActions upload(String url, String field, String name, String... params) throws Exception {
        var request = multipart(url)
                .file(new MockMultipartFile(field, "report.docx", null, new byte[]{1}))
                .file(new MockMultipartFile(field, name, null, new byte[]{1}));
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mockMvc.perform(request.with(csrf()).with(admin()));
    }

    private void verifyNothingStored() {
        verify(fileStorage, never()).store(anyString(), anyString(), any(), anyLong());
    }

    private long count(String entity) {
        return em.createQuery("select count(e) from " + entity + " e", Long.class).getSingleResult();
    }

    private static RequestPostProcessor admin() {
        return user("types@test.com").authorities(new SimpleGrantedAuthority(Role.ROLE_ADMIN.name()));
    }
}
