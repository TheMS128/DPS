package com.project.controllers.admin;

import com.project.dto.admin.teacher.EditTeacherDto;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.services.admin.AdminSubjectService;
import com.project.services.admin.AdminTeacherService;
import com.project.services.admin.AdminUserService;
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

import java.util.List;

import static com.project.models.enums.Role.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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
class AdminTeacherControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminTeacherService teacherService;

    @MockitoBean
    private AdminUserService userService;

    @MockitoBean
    private AdminSubjectService subjectService;

    @Test
    void manageTeachersReturnsOkForAdmin() throws Exception {
        when(userService.searchUsersByRole(eq(Role.ROLE_TEACHER), anyString())).thenReturn(List.of(new User()));
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/teacher/manage")
                        .with(user("admin").authorities(adminAuth)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/teacher/manage");
        assertThat(result.getModelAndView().getModel().get("teachers")).isNotNull();
    }

    @Test
    void manageTeachersForbiddenForStudent() throws Exception {
        var studentAuth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(get("/admin/teacher/manage")
                        .with(user("stud").authorities(studentAuth)))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void createTeacherGetReturnsFormForAdmin() throws Exception {
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/teacher/create")
                        .with(user("admin").authorities(adminAuth)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/teacher/create");
        assertThat(result.getModelAndView().getModel().get("createTeacherDto")).isNotNull();
    }

    @Test
    void createTeacherGetRedirectsForAnonymous() throws Exception {
        MvcResult result = mockMvc.perform(get("/admin/teacher/create"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).contains("/login");
    }

    @Test
    void createTeacherPostRedirectsOnSuccess() throws Exception {
        when(userService.isEmailTaken(anyString())).thenReturn(false);
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/teacher/create")
                        .with(csrf())
                        .with(user("admin").authorities(adminAuth))
                        .param("email", "new_teacher@test.com")
                        .param("fullName", "John Doe")
                        .param("password", "securePass"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/teacher/manage"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void createTeacherPostReturnsFormOnEmailTaken() throws Exception {
        when(userService.isEmailTaken("taken@test.com")).thenReturn(true);
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/teacher/create")
                        .with(csrf())
                        .with(user("admin").authorities(adminAuth))
                        .param("email", "taken@test.com")
                        .param("fullName", "John Doe")
                        .param("password", "securePass"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/teacher/create");
    }

    @Test
    void editTeacherGetReturnsOkForAdmin() throws Exception {
        when(teacherService.getTeacherEditDto(anyString())).thenReturn(new EditTeacherDto());
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/teacher/edit")
                        .with(user("admin").authorities(adminAuth))
                        .param("id", "uuid-123"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/teacher/edit");
    }

    @Test
    void editTeacherGetForbiddenForStudent() throws Exception {
        var studentAuth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(get("/admin/teacher/edit")
                        .with(user("stud").authorities(studentAuth))
                        .param("id", "uuid-123"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void editTeacherPostRedirectsOnSuccess() throws Exception {
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/teacher/edit")
                        .with(csrf())
                        .with(user("admin").authorities(adminAuth))
                        .param("id", "uuid-123")
                        .param("email", "updated@test.com")
                        .param("fullName", "John Updated"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/teacher/manage"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void editTeacherPostReturnsFormOnValidationError() throws Exception {
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/teacher/edit")
                        .with(csrf())
                        .with(user("admin").authorities(adminAuth))
                        .param("id", "uuid-123")
                        .param("email", "not-an-email")
                        .param("fullName", ""))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/teacher/edit");
    }

    @Test
    void updateTeacherSubjectsRedirectsOnSuccess() throws Exception {
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/teacher/update-subjects")
                        .with(csrf())
                        .with(user("admin").authorities(adminAuth))
                        .param("teacherId", "uuid-123")
                        .param("subjectIds", "1", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/teacher/manage"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void updateTeacherSubjectsForbiddenWithoutCsrf() throws Exception {
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/teacher/update-subjects")
                        .with(user("admin").authorities(adminAuth))
                        .param("teacherId", "uuid-123"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void deleteTeacherRedirectsOnSuccess() throws Exception {
        var adminAuth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/teacher/delete")
                        .with(csrf())
                        .with(user("admin").authorities(adminAuth))
                        .param("id", "uuid-123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/teacher/manage"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void deleteTeacherForbiddenForDeanery() throws Exception {
        var deaneryAuth = new SimpleGrantedAuthority(ROLE_DEANERY.name());

        MvcResult result = mockMvc.perform(post("/admin/teacher/delete")
                        .with(csrf())
                        .with(user("dean").authorities(deaneryAuth))
                        .param("id", "uuid-123"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
}
