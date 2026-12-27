package com.project.controllers;

import com.project.models.LabWork;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.storage.FileStorage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Имена загружаемых файлов очищаются во всех местах загрузки и при скачивании.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UploadFileNameTest {

    private static final String CLIENT_NAME = "../../Лаба 1: <итог>?.docx";
    private static final String CLEAN_NAME = "Лаба 1_ _итог__.docx";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @MockitoBean
    private FileStorage fileStorage;

    private Subject subject;
    private LabWork lab;

    @BeforeEach
    void createCourse() {
        when(fileStorage.store(anyString(), anyString(), any(), anyLong())).thenReturn("key");
        when(fileStorage.load(anyString())).thenReturn(new ByteArrayResource(new byte[]{1}));
        em.persist(User.builder().email("names@test.com").password("-").fullName("Админ").role(Role.ROLE_ADMIN).build());
        subject = Subject.builder().title("Сети").build();
        em.persist(subject);
        lab = LabWork.builder().title("Лабораторная").subject(subject).build();
        em.persist(lab);
        sync();
    }

    @Test
    void namesAreCleanedOnUpload() throws Exception {
        mockMvc.perform(multipart("/api/labs/{id}/submissions", lab.getId())
                .file(new MockMultipartFile("files", CLIENT_NAME, null, new byte[]{1})).with(csrf()).with(admin()))
                .andExpect(status().isOk());
        sync();
        upload("/course-content/lab/create", "newAttachments",
                "subjectId", subject.getId().toString(), "title", "Новая", "maxScore", "10");
        upload("/course-content/lecture/create", "newFiles",
                "subjectId", subject.getId().toString(), "title", "Лекция");

        for (String entity : new String[]{"LabSubmissionFile", "LabAttachment", "LectureAttachment"}) {
            assertThat(em.createQuery("select originalFileName from " + entity, String.class).getResultList())
                    .as(entity).containsExactly(CLEAN_NAME);
        }
    }

    @Test
    void oldNamesAreCleanedOnDownload() throws Exception {
        upload("/course-content/lecture/create", "newFiles",
                "subjectId", subject.getId().toString(), "title", "Лекция");
        LectureAttachment attachment = em.createQuery("from LectureAttachment", LectureAttachment.class).getSingleResult();
        attachment.setOriginalFileName(CLIENT_NAME);
        String lectureId = attachment.getLecture().getId().toString();
        sync();

        String header = mockMvc.perform(get("/subjects/download-lecture").param("id", lectureId)
                        .param("fileId", attachment.getId().toString()).with(admin()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);

        assertThat(ContentDisposition.parse(header).getFilename()).isEqualTo(CLEAN_NAME);
    }

    private void upload(String url, String field, String... params) throws Exception {
        var request = multipart(url).file(new MockMultipartFile(field, CLIENT_NAME, null, new byte[]{1}));
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        mockMvc.perform(request.with(csrf()).with(admin())).andExpect(status().is3xxRedirection());
        sync();
    }

    private void sync() {
        em.flush();
        em.clear();
    }

    private static RequestPostProcessor admin() {
        return user("names@test.com").authorities(new SimpleGrantedAuthority(Role.ROLE_ADMIN.name()));
    }
}
