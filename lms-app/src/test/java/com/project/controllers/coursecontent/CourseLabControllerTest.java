package com.project.controllers.coursecontent;

import com.project.dto.course.labs.LabWorkDto;
import com.project.models.Subject;
import com.project.services.coursecontent.CourseDashboardService;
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

import static com.project.models.enums.Role.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CourseLabControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LabService labService;

    @MockitoBean
    private CourseDashboardService dashboardService;

    @BeforeEach
    void allowAccess() {
        when(dashboardService.hasAccessBySubject(anyLong(), anyString(), anyBoolean())).thenReturn(true);
        when(labService.hasAccessByLab(anyLong(), anyString(), anyBoolean())).thenReturn(true);
    }

    @Test
    void manageLabsReturnsOkForAuthorizedTeacher() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);
        when(dashboardService.getSubjectById(subjectId)).thenReturn(new Subject());

        MvcResult result = mockMvc.perform(get("/course-content/labs")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lab/manage"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("subject")).isNotNull();
    }

    @Test
    void manageLabsRedirectsOnAccessDenied() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/labs")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void createLabFormReturnsOkForAdmin() throws Exception {
        Long subjectId = 1L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(get("/course-content/lab/create")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lab/create"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("labWorkDto")).isNotNull();
    }

    @Test
    void createLabFormForbiddenForStudent() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(get("/course-content/lab/create")
                        .with(user("stud").authorities(auth))
                        .param("subjectId", "1"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void createLabPostRedirectsOnSuccess() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MvcResult result = mockMvc.perform(post("/course-content/lab/create")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("subjectId", "1")
                        .param("title", "Lab 1")
                        .param("description", "Desc"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/labs?subjectId=1"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void createLabPostReturnsFormOnValidationError() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MvcResult result = mockMvc.perform(post("/course-content/lab/create")
                        .with(csrf())
                        .with(user("t").authorities(auth))
                        .param("subjectId", "1")
                        .param("title", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lab/create"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("labWorkDto")).isNotNull();
    }

    @Test
    void editLabFormReturnsOk() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(labService.getLabWorkEditDto(anyLong())).thenReturn(new LabWorkDto());

        MvcResult result = mockMvc.perform(get("/course-content/lab/edit")
                        .with(user("t").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lab/edit"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("labWorkDto")).isNotNull();
    }

    @Test
    void editLabFormUnauthorizedForAnonymous() throws Exception {
        MvcResult result = mockMvc.perform(get("/course-content/lab/edit")
                        .param("id", "1"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).contains("/login");
    }

    @Test
    void editLabPostRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(labService.updateLabWork(any())).thenReturn(1L);

        MvcResult result = mockMvc.perform(post("/course-content/lab/edit")
                        .with(csrf())
                        .with(user("t").authorities(auth))
                        .param("id", "1")
                        .param("subjectId", "1")
                        .param("title", "Updated"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/labs?subjectId=1"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void editLabPostReturnsFormOnValidationError() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MvcResult result = mockMvc.perform(post("/course-content/lab/edit")
                        .with(csrf())
                        .with(user("t").authorities(auth))
                        .param("id", "1")
                        .param("title", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/lab/edit"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void deleteLabRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(labService.deleteLabWork(anyLong())).thenReturn(1L);

        MvcResult result = mockMvc.perform(post("/course-content/lab/delete")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/labs?subjectId=1"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void deleteLabForbiddenWithoutCsrf() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/course-content/lab/delete")
                        .with(user("admin").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void changeLabMandatoryRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(labService.changeLabMandatoryStatus(anyLong(), anyBoolean())).thenReturn(1L);

        MvcResult result = mockMvc.perform(post("/course-content/lab/change-mandatory")
                        .with(csrf())
                        .with(user("t").authorities(auth))
                        .param("labId", "1")
                        .param("isMandatory", "true"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void changeLabMandatoryForbiddenForStudent() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(post("/course-content/lab/change-mandatory")
                        .with(csrf())
                        .with(user("s").authorities(auth))
                        .param("labId", "1")
                        .param("isMandatory", "true"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void changeLabMaxScoreRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(labService.changeLabMaxScore(anyLong(), anyInt())).thenReturn(1L);

        MvcResult result = mockMvc.perform(post("/course-content/lab/change-max-score")
                        .with(csrf())
                        .with(user("t").authorities(auth))
                        .param("labId", "1")
                        .param("maxScore", "10"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void changeLabMaxScoreForbiddenWithoutCsrf() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MvcResult result = mockMvc.perform(post("/course-content/lab/change-max-score")
                        .with(user("t").authorities(auth))
                        .param("labId", "1")
                        .param("maxScore", "10"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
}
