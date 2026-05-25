package com.project.controllers.admin;

import com.project.dto.admin.student.EditStudentDto;
import com.project.models.User;
import com.project.services.admin.AdminGroupService;
import com.project.services.admin.AdminStudentService;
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
class AdminStudentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminStudentService studentService;

    @MockitoBean
    private AdminGroupService groupService;

    @MockitoBean
    private AdminUserService userService;

    @Test
    void manageStudentsReturnsOkForAdmin() throws Exception {
        when(userService.searchUsersByRole(eq(ROLE_STUDENT), anyString())).thenReturn(List.of(new User()));
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/students")
                        .with(user("admin").authorities(auth)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/student/manage");
        assertThat(result.getModelAndView().getModel().get("students")).isNotNull();
    }

    @Test
    void manageStudentsForbiddenForStudent() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(get("/admin/students")
                        .with(user("stud").authorities(auth)))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void createStudentGetReturnsFormForAdmin() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/student/create")
                        .with(user("admin").authorities(auth)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/student/create");
        assertThat(result.getModelAndView().getModel().get("createStudentDto")).isNotNull();
    }

    @Test
    void createStudentGetForbiddenForTeacher() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MvcResult result = mockMvc.perform(get("/admin/student/create")
                        .with(user("teach").authorities(auth)))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void createStudentPostRedirectsOnSuccess() throws Exception {
        when(userService.isEmailTaken(anyString())).thenReturn(false);
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/student/create")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("email", "new_student@edu.com")
                        .param("fullName", "Ivan Ivanov")
                        .param("password", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/students"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void createStudentPostReturnsFormOnEmailTaken() throws Exception {
        when(userService.isEmailTaken("busy@edu.com")).thenReturn(true);
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/student/create")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("email", "busy@edu.com")
                        .param("fullName", "Ivan Ivanov")
                        .param("password", "secret123"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/student/create");
    }

    @Test
    void editStudentGetReturnsFormForAdmin() throws Exception {
        when(studentService.getStudentEditDto(anyString())).thenReturn(new EditStudentDto());
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/student/edit")
                        .with(user("admin").authorities(auth))
                        .param("id", "uuid-123"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/student/edit");
    }

    @Test
    void editStudentGetForbiddenForDeanery() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_DEANERY.name());

        MvcResult result = mockMvc.perform(get("/admin/student/edit")
                        .with(user("dean").authorities(auth))
                        .param("id", "uuid-123"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void editStudentPostRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/student/edit")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "uuid-123")
                        .param("fullName", "Updated Name")
                        .param("email", "updated@edu.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/students"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void editStudentPostReturnsFormOnValidationError() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/student/edit")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "uuid-123")
                        .param("fullName", "")
                        .param("email", "invalid-email"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/student/edit");
    }

    @Test
    void updateStudentGroupRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/student/update-group")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("studentId", "uuid-123")
                        .param("selectedGroupId", "10"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/students"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void updateStudentGroupForbiddenWithoutCsrf() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/student/update-group")
                        .with(user("admin").authorities(auth))
                        .param("studentId", "uuid-123"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void deleteStudentRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/student/delete")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "uuid-123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/students"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void deleteStudentForbiddenForStudentRole() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(post("/admin/student/delete")
                        .with(csrf())
                        .with(user("stud").authorities(auth))
                        .param("id", "uuid-123"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
}
