package com.project.controllers.admin;

import com.project.dto.admin.subject.EditSubjectDto;
import com.project.services.admin.AdminGroupService;
import com.project.services.admin.AdminSubjectService;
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

import java.util.Collections;
import java.util.List;

import static com.project.models.enums.AssessmentType.*;
import static com.project.models.enums.ContentStatus.PUBLISHED;
import static com.project.models.enums.Role.*;
import static com.project.models.enums.SubjectType.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminSubjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminSubjectService subjectService;

    @MockitoBean
    private AdminUserService userService;

    @MockitoBean
    private AdminGroupService groupService;

    @Test
    void manageSubjectsReturnsOkForAdmin() throws Exception {
        when(subjectService.searchSubjects(any())).thenReturn(Collections.emptyList());
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/subjects")
                        .with(user("admin").authorities(auth)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/subject/manage");
    }

    @Test
    void manageSubjectsForbiddenForStudent() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(get("/admin/subjects")
                        .with(user("stud").authorities(auth)))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void createSubjectGetReturnsFormForAdmin() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/subject/create")
                        .with(user("admin").authorities(auth)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/subject/create");
    }

    @Test
    void createSubjectGetForbiddenForTeacher() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MvcResult result = mockMvc.perform(get("/admin/subject/create")
                        .with(user("teach").authorities(auth)))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void createSubjectPostRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/create")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("title", "Java 24")
                        .param("subjectType", STANDARD.name())
                        .param("assessmentType", EXAM.name()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/admin/subjects");
    }

    @Test
    void createSubjectPostReturnsFormOnValidationErrors() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/create")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("title", ""))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/subject/create");
    }

    @Test
    void editSubjectGetReturnsFormForAdmin() throws Exception {
        when(subjectService.getSubjectEditDto(anyLong())).thenReturn(new EditSubjectDto());
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin/subject/edit")
                        .with(user("admin").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/subject/edit");
    }

    @Test
    void editSubjectGetForbiddenForStudent() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(get("/admin/subject/edit")
                        .with(user("stud").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void editSubjectPostRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/edit")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "1")
                        .param("title", "Spring Boot 4")
                        .param("subjectType", STANDARD.name())
                        .param("assessmentType", DIFF_CREDIT.name()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/admin/subjects");
    }

    @Test
    void editSubjectPostReturnsFormOnMissingTypes() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/edit")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "1")
                        .param("title", "Updated"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("editSubjectDto")).isNotNull();
    }

    @Test
    void changeSubjectStatusRedirectsOnSuccess() throws Exception {
        when(subjectService.validateSubjectForPublishing(anyLong())).thenReturn(Collections.emptyList());
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/change-status")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("subjectId", "1")
                        .param("newStatus", PUBLISHED.name()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/admin/subjects");
    }

    @Test
    void changeSubjectStatusFlashErrorOnValidationFailure() throws Exception {
        when(subjectService.validateSubjectForPublishing(anyLong())).thenReturn(List.of("No content"));
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/change-status")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("subjectId", "1")
                        .param("newStatus", PUBLISHED.name()))
                .andExpect(flash().attributeExists("subjectStatusError"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void updateSubjectGroupsRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/update-groups")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("subjectId", "1")
                        .param("groupIds", "101", "102"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void updateSubjectGroupsForbiddenForDeanery() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_DEANERY.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/update-groups")
                        .with(csrf())
                        .with(user("dean").authorities(auth))
                        .param("subjectId", "1"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void updateSubjectTeachersRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/update-teachers")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("subjectId", "1")
                        .param("teacherIds", "uuid-1"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void updateSubjectTeachersForbiddenForStudent() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/update-teachers")
                        .with(csrf())
                        .with(user("stud").authorities(auth))
                        .param("subjectId", "1"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void changeSubjectTypeRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/change-type")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("subjectId", "1")
                        .param("newType", PRACTICE.name()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void changeSubjectTypeForbiddenWithoutCsrf() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/change-type")
                        .with(user("admin").authorities(auth))
                        .param("subjectId", "1")
                        .param("newType", DIPLOMA.name()))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void changeAssessmentTypeRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/change-assessment")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("subjectId", "1")
                        .param("newType", CREDIT.name()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void changeAssessmentTypeFlashErrorOnServiceException() throws Exception {
        doThrow(new IllegalArgumentException("Invalid transition")).when(subjectService).changeAssessmentType(anyLong(), any());
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/change-assessment")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("subjectId", "1")
                        .param("newType", EXAM.name()))
                .andExpect(flash().attributeExists("subjectStatusError"))
                .andReturn();

        assertThat(result.getFlashMap().get("subjectStatusError")).isEqualTo("Invalid transition");
    }

    @Test
    void deleteSubjectRedirectsOnSuccess() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/delete")
                        .with(csrf())
                        .with(user("admin").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/admin/subjects");
    }

    @Test
    void deleteSubjectForbiddenForTeacher() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        MvcResult result = mockMvc.perform(post("/admin/subject/delete")
                        .with(csrf())
                        .with(user("teach").authorities(auth))
                        .param("id", "1"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
}
