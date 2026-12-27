package com.project.controllers.labs;

import com.project.dto.api.LabVersionDto;
import com.project.dto.course.labs.LabSubmissionDto;
import com.project.services.lab.LabService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.List;

import static com.project.models.enums.Role.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LabControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LabService labService;

    @BeforeEach
    void allowAccess() {
        when(labService.hasAccessByLab(anyLong(), anyString(), anyBoolean())).thenReturn(true);
        when(labService.getLabIdByVersion(anyLong())).thenReturn(1L);
        when(labService.getLabIdByAttachment(anyLong())).thenReturn(1L);
    }

    @Test
    void viewSubmissionsReturnsViewForTeacher() throws Exception {
        Long labId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        LabSubmissionDto mockSubmission = new LabSubmissionDto("Иван Иванов", "ПРИ-123",
                List.of(new LabVersionDto(5L, 1, LocalDateTime.now(), false, null, null, List.of())));

        when(labService.getSubmissionsForLab(labId)).thenReturn(List.of(mockSubmission));

        MvcResult result = mockMvc.perform(get("/labs/{id}/submissions", labId)
                        .with(user(email).authorities(auth)))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lab/submissions"))
                .andExpect(model().attributeExists("submissions"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void viewSubmissionsForbiddenForStudent() throws Exception {
        Long labId = 1L;
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(get("/labs/{id}/submissions", labId)
                        .with(user(email).authorities(auth)))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void gradeLabRedirectsOnSuccess() throws Exception {
        Long labId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MvcResult result = mockMvc.perform(post("/labs/grade")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("versionId", "100")
                        .param("score", "5.0"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/labs/" + labId + "/submissions"))
                .andExpect(flash().attributeExists("successMessage"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void gradeLabRedirectsWithErrorOnServiceException() throws Exception {
        Long labId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        doThrow(new IllegalArgumentException("Invalid score")).when(labService).gradeLab(any());

        MvcResult result = mockMvc.perform(post("/labs/grade")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("versionId", "100")
                        .param("score", "100.0"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/labs/" + labId + "/submissions"))
                .andExpect(flash().attributeExists("errorMessage"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void deleteLabAttachmentRedirectsOnSuccess() throws Exception {
        Long labId = 1L;
        Long attachmentId = 5L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/labs/lab/attachment/delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("attachmentId", attachmentId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/lab/edit?id=" + labId))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void deleteLabAttachmentForbiddenForStudent() throws Exception {
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(post("/labs/lab/attachment/delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("attachmentId", "5"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
}
