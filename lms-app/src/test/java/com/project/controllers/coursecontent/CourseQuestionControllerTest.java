package com.project.controllers.coursecontent;

import com.project.dto.course.tests.QuestionDto;
import com.project.models.Subject;
import com.project.models.Test;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.CourseQuestionService;
import com.project.services.coursecontent.CourseTestService;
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

import static com.project.models.enums.QuestionType.*;
import static com.project.models.enums.Role.ROLE_ADMIN;
import static com.project.models.enums.Role.ROLE_TEACHER;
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
class CourseQuestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CourseQuestionService questionService;

    @MockitoBean
    private CourseTestService testService;

    @MockitoBean
    private CourseDashboardService dashboardService;

    @org.junit.jupiter.api.Test
    void manageQuestionsReturnsViewOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());

        Test mockTest = new Test();
        Subject mockSubject = new Subject();
        mockSubject.setId(10L);
        mockTest.setSubject(mockSubject);

        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(true);
        when(testService.getTestById(testId)).thenReturn(mockTest);

        MvcResult result = mockMvc.perform(get("/course-content/test/questions")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/questions"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("test")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void manageQuestionsRedirectsOnAccessDenied() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/test/questions")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void createQuestionGetReturnsViewOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(true);
        when(questionService.getNewQuestionDto(testId)).thenReturn(new QuestionDto());

        MvcResult result = mockMvc.perform(get("/course-content/test/question-create")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/question-create"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("questionDto")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void createQuestionGetRedirectsOnAccessDenied() throws Exception {
        Long testId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(testService.hasAccessByTest(eq(testId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/test/question-create")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void createQuestionPostRedirectsOnSuccess() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(anyLong(), eq(email), anyBoolean())).thenReturn(true);
        when(questionService.validateQuestionDto(any())).thenReturn(List.of());

        MvcResult result = mockMvc.perform(post("/course-content/test/question-create")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("testId", "1")
                        .param("subjectId", "10")
                        .param("text", "Question text")
                        .param("type", SINGLE.name())
                        .param("points", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/test/questions?testId=1"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void createQuestionPostReturnsFormOnLogicError() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(anyLong(), eq(email), anyBoolean())).thenReturn(true);
        when(questionService.validateQuestionDto(any())).thenReturn(List.of("Missing correct answer"));

        MvcResult result = mockMvc.perform(post("/course-content/test/question-create")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("testId", "1")
                        .param("subjectId", "10")
                        .param("text", "Question text")
                        .param("type", MULTIPLE.name())
                        .param("points", "1.0"))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/question-create"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @org.junit.jupiter.api.Test
    void editQuestionGetReturnsViewOnSuccess() throws Exception {
        Long qId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(questionService.hasAccessByQuestion(eq(qId), eq(email), anyBoolean())).thenReturn(true);
        when(questionService.getQuestionEditDto(qId)).thenReturn(new QuestionDto());

        MvcResult result = mockMvc.perform(get("/course-content/test/question-edit")
                        .with(user(email).authorities(auth))
                        .param("id", qId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("course-content/test/question-edit"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("questionDto")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void editQuestionGetRedirectsOnAccessDenied() throws Exception {
        Long qId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(questionService.hasAccessByQuestion(eq(qId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(get("/course-content/test/question-edit")
                        .with(user(email).authorities(auth))
                        .param("id", qId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void editQuestionPostRedirectsOnSuccess() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(anyLong(), eq(email), anyBoolean())).thenReturn(true);
        when(questionService.validateQuestionDto(any())).thenReturn(List.of());

        MvcResult result = mockMvc.perform(post("/course-content/test/question-edit")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", "1")
                        .param("testId", "5")
                        .param("subjectId", "10")
                        .param("text", "Updated Text")
                        .param("type", OPEN.name())
                        .param("points", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/test/questions?testId=5"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void editQuestionPostRedirectsToAccessDeniedOnForbidden() throws Exception {
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(dashboardService.hasAccessBySubject(anyLong(), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(post("/course-content/test/question-edit")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", "1")
                        .param("subjectId", "10"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void deleteQuestionRedirectsOnSuccess() throws Exception {
        Long qId = 1L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());
        when(questionService.hasAccessByQuestion(eq(qId), eq(email), anyBoolean())).thenReturn(true);
        when(questionService.deleteQuestion(qId)).thenReturn(5L);

        MvcResult result = mockMvc.perform(post("/course-content/test/question-delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", qId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/test/questions?testId=5"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void deleteQuestionRedirectsToAccessDeniedOnForbidden() throws Exception {
        Long qId = 1L;
        String email = "teacher@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_TEACHER.name());
        when(questionService.hasAccessByQuestion(eq(qId), eq(email), anyBoolean())).thenReturn(false);

        MvcResult result = mockMvc.perform(post("/course-content/test/question-delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("id", qId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }
}
