package com.project.controllers.coursecontent;

import com.project.dto.course.tests.TestDto;
import com.project.dto.course.tests.TestStatsDto;
import com.project.models.Subject;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.CourseTestService;
import com.project.services.report.ReportService;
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

import static com.project.models.enums.ContentStatus.HIDDEN;
import static com.project.models.enums.ContentStatus.PUBLISHED;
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
class CourseTestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CourseTestService testService;

    @MockitoBean
    private CourseDashboardService dashboardService;

    @MockitoBean
    private ReportService reportService;

    @org.junit.jupiter.api.Test
    void manageTestsReturnsViewOnSuccess() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);
        when(dashboardService.getSubjectById(subjectId)).thenReturn(new Subject());
        when(testService.getTestQuestionCounts(subjectId)).thenReturn(Collections.emptyMap());

        MvcResult result = mockMvc.perform(get("/course-content/tests")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/manage"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("subject")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void manageTestsRedirectsOnAccessDenied() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/tests")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void createTestGetReturnsViewOnSuccess() throws Exception {
        Long subjectId = 1L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(get("/course-content/test/create")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/create"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("testDto")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void createTestGetRedirectsOnAccessDenied() throws Exception {
        Long subjectId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(eq(subjectId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/test/create")
                        .with(user(email).authorities(auth))
                        .param("subjectId", subjectId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void createTestPostRedirectsOnSuccess() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(anyLong(), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(post("/course-content/test/create")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("subjectId", "1")
                        .param("title", "Final Exam")
                        .param("description", "Desc"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/tests?subjectId=1"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void createTestPostReturnsFormOnValidationError() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(anyLong(), eq(email), anyBoolean())).thenReturn(true);

        MvcResult result = mockMvc.perform(post("/course-content/test/create")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("subjectId", "1")
                        .param("title", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/create"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @org.junit.jupiter.api.Test
    void editTestGetReturnsViewOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(true);
        when(testService.getTestEditDto(testId)).thenReturn(new TestDto());

        MvcResult result = mockMvc.perform(get("/course-content/test/edit")
                        .with(user(email).authorities(auth))
                        .param("id", testId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/edit"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("testDto")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void editTestGetRedirectsOnAccessDenied() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/test/edit")
                        .with(user(email).authorities(auth))
                        .param("id", testId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void editTestPostRedirectsOnSuccess() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(anyLong(), eq(email), anyBoolean())).thenReturn(true);
        when(testService.updateTest(any())).thenReturn(10L);

        MvcResult result = mockMvc.perform(post("/course-content/test/edit")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", "1")
                        .param("title", "Updated Test")
                        .param("status", HIDDEN.name()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/tests?subjectId=10"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void editTestPostReturnsFormOnPublishValidationFailure() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(anyLong(), eq(email), anyBoolean())).thenReturn(true);
        when(testService.validateTestForPublishing(anyLong())).thenReturn(List.of("No questions"));

        MvcResult result = mockMvc.perform(post("/course-content/test/edit")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", "1")
                        .param("title", "Test")
                        .param("status", PUBLISHED.name()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/edit"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @org.junit.jupiter.api.Test
    void deleteTestRedirectsOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(true);
        when(testService.deleteTest(testId)).thenReturn(5L);

        MvcResult result = mockMvc.perform(post("/course-content/test/delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", testId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/tests?subjectId=5"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void deleteTestRedirectsToAccessDeniedOnForbidden() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(post("/course-content/test/delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", testId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void changeTestStatusRedirectsOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(true);
        when(testService.changeTestStatus(eq(testId), any())).thenReturn(10L);

        MvcResult result = mockMvc.perform(post("/course-content/test/change-status")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString())
                        .param("newStatus", HIDDEN.name()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/tests?subjectId=10"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void changeTestStatusFlashErrorOnPublishingEmptyTest() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        com.project.models.Test mockTest = new com.project.models.Test();
        Subject mockSubject = new Subject();
        mockSubject.setId(5L);
        mockTest.setSubject(mockSubject);

        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(true);
        when(testService.validateTestForPublishing(testId)).thenReturn(List.of("Error"));
        when(testService.getTestById(testId)).thenReturn(mockTest);

        MvcResult result = mockMvc.perform(post("/course-content/test/change-status")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString())
                        .param("newStatus", PUBLISHED.name()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"))
                .andExpect(redirectedUrl("/course-content/tests?subjectId=5"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void changeTestMandatoryStatusRedirectsOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(true);
        when(testService.changeTestMandatoryStatus(eq(testId), anyBoolean())).thenReturn(10L);

        MvcResult result = mockMvc.perform(post("/course-content/test/change-mandatory")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString())
                        .param("isMandatory", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/tests?subjectId=10"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void changeTestMandatoryStatusForbiddenForStudent() throws Exception {
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(post("/course-content/test/change-mandatory")
                        .with(csrf())
                        .with(user("stud").authorities(auth))
                        .param("testId", "1")
                        .param("isMandatory", "false"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @org.junit.jupiter.api.Test
    void testStatsReturnsViewOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(true);
        when(testService.getTestStats(testId)).thenReturn(new TestStatsDto());

        MvcResult result = mockMvc.perform(get("/course-content/test/stats")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/stats"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("statsModel")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void testStatsRedirectsOnAccessDenied() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/test/stats")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void exportTestResultsReturnsFileOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        byte[] mockData = new byte[]{1, 2, 3};

        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(true);
        when(reportService.generateTestResultsExcel(testId)).thenReturn(mockData);

        MvcResult result = mockMvc.perform(get("/course-content/test/export-results")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn();

        assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(mockData);
    }

    @org.junit.jupiter.api.Test
    void exportTestResultsReturnsForbiddenOnAccessDenied() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/test/export-results")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
}
