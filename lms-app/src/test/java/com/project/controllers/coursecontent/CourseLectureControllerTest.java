package com.project.controllers.coursecontent;

import com.project.dto.course.lectures.LectureDto;
import com.project.models.Subject;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.CourseLectureService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static com.project.models.enums.ContentStatus.HIDDEN;
import static com.project.models.enums.ContentStatus.PUBLISHED;
import static com.project.models.enums.Role.ROLE_ADMIN;
import static com.project.models.enums.Role.ROLE_TEACHER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CourseLectureControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CourseLectureService lectureService;

    @MockitoBean
    private CourseDashboardService dashboardService;

    @Test
    void manageLecturesReturnsOkOnSuccess() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);
        when(dashboardService.getSubjectById(subjectId)).thenReturn(new Subject());

        MvcResult result = mockMvc.perform(get("/course-content/lectures")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lecture/manage"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("subject")).isNotNull();
    }

    @Test
    void manageLecturesRedirectsOnAccessDenied() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/lectures")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void createLectureGetReturnsFormOnSuccess() throws Exception {
        Long subjectId = 1L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(get("/course-content/lecture/create")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lecture/create"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("lectureDto")).isNotNull();
    }

    @Test
    void createLectureGetRedirectsOnAccessDenied() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/lecture/create")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void createLecturePostRedirectsOnSuccess() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MockMultipartFile mockFile = new MockMultipartFile(
                "newFiles",
                "lecture_notes.pdf",
                "application/pdf",
                "dummy content".getBytes()
        );

        when(dashboardService.hasAccessBySubject(anyLong(), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(multipart("/course-content/lecture/create")
                        .file(mockFile)
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString())
                        .param("title", "Lecture Title")
                        .param("description", "Content Description"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/lectures?subjectId=" + subjectId))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void createLecturePostReturnsFormOnValidationError() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(anyLong(), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(post("/course-content/lecture/create")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("subjectId", "1")
                        .param("title", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lecture/create"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void editLectureGetReturnsFormOnSuccess() throws Exception {
        Long lectureId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(lectureService.hasAccessByLecture(eq(lectureId), eq(email), anyBoolean())).thenReturn(true);
        when(lectureService.getLectureEditDto(lectureId)).thenReturn(new LectureDto());

        MvcResult result = mockMvc.perform(get("/course-content/lecture/edit")
                        .with(user(email).authorities(auth))
                        .param("id", lectureId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lecture/edit"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("lectureDto")).isNotNull();
    }

    @Test
    void editLectureGetRedirectsOnAccessDenied() throws Exception {
        Long lectureId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(lectureService.hasAccessByLecture(eq(lectureId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/lecture/edit")
                        .with(user(email).authorities(auth))
                        .param("id", lectureId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void editLecturePostRedirectsOnSuccess() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(lectureService.hasAccessByLecture(anyLong(), eq(email), anyBoolean())).thenReturn(true);
        when(lectureService.updateLecture(any())).thenReturn(10L);

        MvcResult result = mockMvc.perform(post("/course-content/lecture/edit")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", "1")
                        .param("subjectId", "10")
                        .param("title", "Updated Title"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/lectures?subjectId=10"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void editLecturePostReturnsFormOnValidationError() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(lectureService.hasAccessByLecture(anyLong(), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(post("/course-content/lecture/edit")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", "1")
                        .param("title", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lecture/edit"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void deleteLectureRedirectsOnSuccess() throws Exception {
        Long lectureId = 1L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(lectureService.hasAccessByLecture(eq(lectureId), eq(email), anyBoolean())).thenReturn(true);
        when(lectureService.deleteLecture(lectureId)).thenReturn(5L);

        MvcResult result = mockMvc.perform(post("/course-content/lecture/delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", lectureId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/lectures?subjectId=5"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void deleteLectureRedirectsToAccessDeniedOnFailure() throws Exception {
        Long lectureId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(lectureService.hasAccessByLecture(eq(lectureId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(post("/course-content/lecture/delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", lectureId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void changeLectureStatusRedirectsOnSuccess() throws Exception {
        Long lectureId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(lectureService.hasAccessByLecture(eq(lectureId), eq(email), anyBoolean())).thenReturn(true);
        when(lectureService.changeLectureStatus(eq(lectureId), any())).thenReturn(5L);

        MvcResult result = mockMvc.perform(post("/course-content/lecture/change-status")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", lectureId.toString())
                        .param("status", PUBLISHED.name()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/lectures?subjectId=5"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void changeLectureStatusRedirectsToAccessDeniedOnFailure() throws Exception {
        Long lectureId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(lectureService.hasAccessByLecture(eq(lectureId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(post("/course-content/lecture/change-status")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", lectureId.toString())
                        .param("status", HIDDEN.name()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }
}
