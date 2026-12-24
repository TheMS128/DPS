package com.project.controllers.subject;

import com.project.dto.subjects.FileDownloadDto;
import com.project.dto.subjects.StudentGradeDto;
import com.project.dto.subjects.SubjectDetailsDto;
import com.project.models.Subject;
import com.project.services.lab.LabService;
import com.project.services.subject.SubjectViewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Collections;
import java.util.List;

import static com.project.models.enums.Role.ROLE_STUDENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SubjectViewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SubjectViewService subjectViewService;

    @MockitoBean
    private LabService labService;

    @Test
    void indexReturnsViewWithSubjectsForStudent() throws Exception {
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());
        when(subjectViewService.getSubjectsForUser(eq(email), anyBoolean(), anyBoolean())).thenReturn(List.of(new Subject()));

        MvcResult result = mockMvc.perform(get("/subjects")
                        .with(user(email).authorities(auth)))
                .andExpect(status().isOk())
                .andExpect(view().name("subject/index"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("subjects")).isNotNull();
    }

    @Test
    void indexRedirectsToLoginForAnonymous() throws Exception {
        MvcResult result = mockMvc.perform(get("/subjects"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).contains("/login");
    }

    @Test
    void detailsReturnsViewForAuthorizedStudent() throws Exception {
        Long subjectId = 1L;
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());
        SubjectDetailsDto mockDto = new SubjectDetailsDto(
                new Subject(), Collections.emptyList(), Collections.emptyList(), true
        );

        when(subjectViewService.getSubjectDetails(eq(subjectId), eq(email), anyBoolean())).thenReturn(mockDto);
        when(labService.getStudentSubmissionsMap(eq(subjectId), eq(email))).thenReturn(Collections.emptyMap());

        StudentGradeDto mockGrade = new StudentGradeDto();
        mockGrade.setCurrentScore(0f);
        mockGrade.setIsAllMandatoryLabsSubmitted(true);
        mockGrade.setFinalGrade("2 (Неудовлетворительно)");

        when(subjectViewService.calculateStudentGrade(eq(subjectId), eq(email))).thenReturn(mockGrade);

        MvcResult result = mockMvc.perform(get("/subjects/details/{id}", subjectId)
                        .with(user(email).authorities(auth)))
                .andExpect(status().isOk())
                .andExpect(view().name("subject/details"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("subject")).isNotNull();
        assertThat(result.getModelAndView().getModel().get("gradeInfo")).isNotNull();
    }

    @Test
    void detailsRedirectsToAccessDeniedOnSecurityException() throws Exception {
        Long subjectId = 1L;
        String email = "unauthorized@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        when(subjectViewService.getSubjectDetails(anyLong(), anyString(), anyBoolean()))
                .thenThrow(new SecurityException("No access"));

        MvcResult result = mockMvc.perform(get("/subjects/details/{id}", subjectId)
                        .with(user(email).authorities(auth)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void downloadLectureReturnsResourceOnSuccess() throws Exception {
        Long lectureId = 1L;
        Long fileId = 10L;
        String email = "user@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());
        Resource mockResource = new ByteArrayResource("test content".getBytes());
        FileDownloadDto mockDto = new FileDownloadDto(mockResource, "test.pdf");

        when(subjectViewService.getLectureResource(eq(lectureId), eq(fileId), eq(email), anyBoolean())).thenReturn(mockDto);

        MvcResult result = mockMvc.perform(get("/subjects/download-lecture")
                        .with(user(email).authorities(auth))
                        .param("id", lectureId.toString())
                        .param("fileId", fileId.toString()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"test.pdf\"; filename*=UTF-8''test.pdf"))
                .andReturn();

        assertThat(result.getResponse().getContentAsByteArray()).isNotEmpty();
    }

    @Test
    void downloadLectureReturnsNotFoundOnException() throws Exception {
        Long lectureId = 1L;
        Long fileId = 99L;
        String email = "user@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        when(subjectViewService.getLectureResource(anyLong(), anyLong(), anyString(), anyBoolean()))
                .thenThrow(new RuntimeException("File not found"));

        MvcResult result = mockMvc.perform(get("/subjects/download-lecture")
                        .with(user(email).authorities(auth))
                        .param("id", lectureId.toString())
                        .param("fileId", fileId.toString()))
                .andExpect(status().isNotFound())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
    }
}
