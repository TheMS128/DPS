package com.project.controllers.admin;

import com.project.dto.admin.group.EditGroupDto;
import com.project.models.Group;
import com.project.services.admin.AdminGroupService;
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
class AdminGroupControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminGroupService groupService;

    @MockitoBean
    private AdminUserService userService;

    @Test
    void manageGroupsReturnsOkForAdmin() throws Exception {
        when(groupService.searchGroups(anyString())).thenReturn(List.of(new Group()));
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/groups")
                        .with(user("admin").authorities(auth))
                        .param("searchString", "test"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/group/manage");
        assertThat(result.getModelAndView().getModel().get("groupsList")).isNotNull();
    }

    @Test
    void manageGroupsReturnsForbiddenForStudent() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(get("/admin/groups")
                        .with(user("stud").authorities(auth)))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void createGroupGetReturnsFormForAdmin() throws Exception {
        when(groupService.getStudentsWithoutGroup()).thenReturn(List.of());
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/group/create")
                        .with(user("admin").authorities(auth)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/group/create");
        assertThat(result.getModelAndView().getModel().get("createGroupDto")).isNotNull();
    }

    @Test
    void createGroupGetForbiddenForTeacher() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MvcResult result = mockMvc.perform(get("/admin/group/create")
                        .with(user("teach").authorities(auth)))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void createGroupPostRedirectsOnSuccess() throws Exception {
        when(groupService.isGroupNameTaken(anyString())).thenReturn(false);
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/group/create")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("groupName", "P-101"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/groups"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void createGroupPostReturnsFormOnNameTaken() throws Exception {
        when(groupService.isGroupNameTaken("P-101")).thenReturn(true);
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/group/create")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("groupName", "P-101"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/group/create");
    }

    @Test
    void editGroupGetReturnsFormForAdmin() throws Exception {
        when(groupService.getGroupEditDto(anyLong())).thenReturn(new EditGroupDto());
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/group/edit")
                        .with(user("admin").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/group/edit");
    }

    @Test
    void editGroupGetForbiddenForDeanery() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_DEANERY.name());

        MvcResult result = mockMvc.perform(get("/admin/group/edit")
                        .with(user("dean").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void editGroupPostRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/group/edit")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "1")
                        .param("groupName", "P-102"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/groups"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void editGroupPostReturnsFormOnValidationError() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/group/edit")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "1")
                        .param("groupName", ""))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/group/edit");
    }

    @Test
    void updateGroupStudentsRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/group/update-students")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("groupId", "1")
                        .param("studentIds", "uuid-1", "uuid-2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/groups"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void updateGroupStudentsForbiddenWithoutCsrf() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/group/update-students")
                        .with(user("admin").authorities(auth))
                        .param("groupId", "1"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void deleteGroupRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/group/delete")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/groups"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void deleteGroupForbiddenForStudent() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(post("/admin/group/delete")
                        .with(csrf())
                        .with(user("stud").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
}
