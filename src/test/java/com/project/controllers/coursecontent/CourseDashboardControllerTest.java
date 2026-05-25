package com.project.controllers.coursecontent;

import com.project.dto.subjects.CourseContentDto;
import com.project.services.coursecontent.CourseDashboardService;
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

import static com.project.models.enums.ContentStatus.HIDDEN;
import static com.project.models.enums.ContentStatus.PUBLISHED;
import static com.project.models.enums.Role.ROLE_ADMIN;
import static com.project.models.enums.Role.ROLE_TEACHER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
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
class CourseDashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CourseDashboardService courseDashboardService;

    @Test
    void indexReturnsDashboardViewOnSuccess() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        CourseContentDto mockDto = new CourseContentDto();
        mockDto.setStatus(HIDDEN);

        when(courseDashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);
        when(courseDashboardService.getCourseContentDto(subjectId)).thenReturn(mockDto);

        MvcResult result = mockMvc.perform(get("/course-content")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/index"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("contentModel")).isNotNull();
    }

    @Test
    void indexRedirectsToAccessDeniedOnFailure() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(courseDashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void changeSubjectStatusRedirectsOnSuccess() throws Exception {
        Long subjectId = 1L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(courseDashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(post("/course-content/change-subject-status")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString())
                        .param("status", HIDDEN.name()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content?subjectId=" + subjectId))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void changeSubjectStatusReturnsFlashErrorOnValidationFailure() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(courseDashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);
        when(courseDashboardService.validateSubjectForPublishing(subjectId)).thenReturn(List.of("No lectures"));

        MvcResult result = mockMvc.perform(post("/course-content/change-subject-status")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString())
                        .param("status", PUBLISHED.name()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("subjectStatusError"))
                .andReturn();

        assertThat(result.getFlashMap().get("subjectStatusError").toString()).contains("No lectures");
    }

    @Test
    void updateGroupsRedirectsOnSuccess() throws Exception {
        Long subjectId = 1L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(courseDashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(post("/course-content/update-groups")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString())
                        .param("selectedGroupIds", "1", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content?subjectId=" + subjectId))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void updateGroupsRedirectsToAccessDeniedOnForbidden() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(courseDashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(post("/course-content/update-groups")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }
}
