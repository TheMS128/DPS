package com.project.controllers.admin;

import com.project.dto.admin.deanery.EditDeaneryDto;
import com.project.models.User;
import com.project.services.admin.AdminDeaneryService;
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
class AdminDeaneryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminDeaneryService deaneryService;

    @MockitoBean
    private AdminUserService userService;

    @Test
    void manageDeaneryReturnsOkForAdmin() throws Exception {
        when(userService.searchUsersByRole(eq(ROLE_DEANERY), any())).thenReturn(List.of(new User()));

        MvcResult result = mockMvc.perform(get("/admin/deanery/manage")
                        .with(user("admin").authorities(new SimpleGrantedAuthority(ROLE_ADMIN.name()))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/deanery/manage"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("deaneryStaff")).isNotNull();
    }

    @Test
    void manageDeaneryReturnsForbiddenForStudent() throws Exception {
        mockMvc.perform(get("/admin/deanery/manage")
                        .with(user("student").authorities(new SimpleGrantedAuthority(ROLE_STUDENT.name()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void createDeaneryGetReturnsFormForAdmin() throws Exception {
        mockMvc.perform(get("/admin/deanery/create")
                        .with(user("admin").authorities(new SimpleGrantedAuthority(ROLE_ADMIN.name()))))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("createDeaneryDto"))
                .andExpect(view().name("admin/deanery/create"));
    }

    @Test
    void createDeaneryGetForbiddenForTeacher() throws Exception {
        mockMvc.perform(get("/admin/deanery/create")
                        .with(user("teacher").authorities(new SimpleGrantedAuthority(ROLE_TEACHER.name()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void createDeaneryPostRedirectsOnSuccess() throws Exception {
        when(userService.isEmailTaken(anyString())).thenReturn(false);

        MvcResult result = mockMvc.perform(post("/admin/deanery/create")
                        .with(csrf())
                        .with(user("admin").authorities(new SimpleGrantedAuthority(ROLE_ADMIN.name())))
                        .param("email", "new@test.com")
                        .param("fullName", "New Dean")
                        .param("password", "securePass123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/deanery/manage"))
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/admin/deanery/manage");
    }

    @Test
    void createDeaneryPostReturnsFormOnEmailTaken() throws Exception {
        when(userService.isEmailTaken("taken@test.com")).thenReturn(true);

        mockMvc.perform(post("/admin/deanery/create")
                        .with(csrf())
                        .with(user("admin").authorities(new SimpleGrantedAuthority(ROLE_ADMIN.name())))
                        .param("email", "taken@test.com")
                        .param("fullName", "Name")
                        .param("password", "pass"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors())
                .andExpect(view().name("admin/deanery/create"));
    }

    @Test
    void editDeaneryGetReturnsOkForAdmin() throws Exception {
        when(deaneryService.getDeaneryEditDto(anyString())).thenReturn(new EditDeaneryDto());

        mockMvc.perform(get("/admin/deanery/edit")
                        .with(user("admin").authorities(new SimpleGrantedAuthority(ROLE_ADMIN.name())))
                        .param("id", "uuid-123"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("editDeaneryDto"))
                .andExpect(view().name("admin/deanery/edit"));
    }

    @Test
    void editDeaneryGetForbiddenForStudent() throws Exception {
        mockMvc.perform(get("/admin/deanery/edit")
                        .with(user("student").authorities(new SimpleGrantedAuthority(ROLE_STUDENT.name())))
                        .param("id", "uuid-123"))
                .andExpect(status().isForbidden());
    }

    @Test
    void editDeaneryPostRedirectsOnSuccess() throws Exception {
        mockMvc.perform(post("/admin/deanery/edit")
                        .with(csrf())
                        .with(user("admin").authorities(new SimpleGrantedAuthority(ROLE_ADMIN.name())))
                        .param("id", "uuid-123")
                        .param("email", "update@test.com")
                        .param("fullName", "Updated Name"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/deanery/manage"));
    }

    @Test
    void editDeaneryPostReturnsFormOnValidationError() throws Exception {
        mockMvc.perform(post("/admin/deanery/edit")
                        .with(csrf())
                        .with(user("admin").authorities(new SimpleGrantedAuthority(ROLE_ADMIN.name())))
                        .param("id", "uuid-123")
                        .param("email", "invalid-email")
                        .param("fullName", ""))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors())
                .andExpect(view().name("admin/deanery/edit"));
    }

    @Test
    void deleteDeaneryRedirectsOnSuccess() throws Exception {
        mockMvc.perform(post("/admin/deanery/delete")
                        .with(csrf())
                        .with(user("admin").authorities(new SimpleGrantedAuthority(ROLE_ADMIN.name())))
                        .param("id", "uuid-123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/deanery/manage"));
    }

    @Test
    void deleteDeaneryReturnsForbiddenWithoutCsrf() throws Exception {
        mockMvc.perform(post("/admin/deanery/delete")
                        .with(user("admin").authorities(new SimpleGrantedAuthority(ROLE_ADMIN.name())))
                        .param("id", "uuid-123"))
                .andExpect(status().isForbidden());
    }
}
