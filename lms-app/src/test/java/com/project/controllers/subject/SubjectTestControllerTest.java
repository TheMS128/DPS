package com.project.controllers.subject;

import com.project.dto.course.tests.StartTestDto;
import com.project.dto.course.tests.SubmitTestDto;
import com.project.dto.course.tests.TakeTestDto;
import com.project.models.Subject;
import com.project.models.Test;
import com.project.models.TestAttempt;
import com.project.services.subject.SubjectTestService;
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

import static com.project.models.enums.Role.ROLE_STUDENT;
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
class SubjectTestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SubjectTestService subjectTestService;

    @org.junit.jupiter.api.Test
    void startTestReturnsViewOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        Test mockTest = createMockTest();
        StartTestDto mockDto = new StartTestDto(mockTest, 0, true, false, List.of());
        when(subjectTestService.getStartTestInfo(eq(testId), eq(email))).thenReturn(mockDto);

        MvcResult result = mockMvc.perform(get("/subjects/start-test")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("subject/start-test"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("test")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void startTestRedirectsToAccessDeniedOnSecurityException() throws Exception {
        Long testId = 1L;
        String email = "hacker@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());
        when(subjectTestService.getStartTestInfo(anyLong(), anyString())).thenThrow(new SecurityException("Access Denied"));

        MvcResult result = mockMvc.perform(get("/subjects/start-test")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void takeTestReturnsViewOnSuccess() throws Exception {
        Long testId = 1L;
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());
        when(subjectTestService.prepareTakeTest(eq(testId), eq(email))).thenReturn(new TakeTestDto());

        MvcResult result = mockMvc.perform(get("/subjects/take-test")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("subject/take-test"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("takeTestDto")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void takeTestRedirectsToStartWithoutActiveAttempt() throws Exception {
        Long testId = 1L;
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());
        when(subjectTestService.prepareTakeTest(anyLong(), anyString())).thenThrow(new IllegalStateException("Попытка не начата"));

        MvcResult result = mockMvc.perform(get("/subjects/take-test")
                        .with(user(email).authorities(auth))
                        .param("testId", testId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/subjects/start-test?testId=" + testId))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void submitTestRedirectsToResultOnSuccess() throws Exception {
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());
        when(subjectTestService.submitAndCalculateTest(any(SubmitTestDto.class), eq(email))).thenReturn(50L);

        MvcResult result = mockMvc.perform(post("/subjects/submit-test")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("testAttemptId", "50"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/subjects/test-result?attemptId=50"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @org.junit.jupiter.api.Test
    void submitTestForbiddenWithoutCsrf() throws Exception {
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(post("/subjects/submit-test")
                        .with(user(email).authorities(auth))
                        .param("testAttemptId", "50"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @org.junit.jupiter.api.Test
    void testResultReturnsViewOnSuccess() throws Exception {
        Long attemptId = 100L;
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        TestAttempt mockAttempt = new TestAttempt();
        mockAttempt.setTest(createMockTest());

        when(subjectTestService.getTestResult(eq(attemptId), eq(email))).thenReturn(mockAttempt);

        MvcResult result = mockMvc.perform(get("/subjects/test-result")
                        .with(user(email).authorities(auth))
                        .param("attemptId", attemptId.toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("subject/result-test"))
                .andReturn();

        assertThat(result.getModelAndView().getModel().get("attempt")).isNotNull();
    }

    @org.junit.jupiter.api.Test
    void testResultRedirectsToLoginForAnonymous() throws Exception {
        Long attemptId = 100L;

        MvcResult result = mockMvc.perform(get("/subjects/test-result")
                        .param("attemptId", attemptId.toString()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).contains("/login");
    }

    private Test createMockTest() {
        Subject mockSubject = new Subject();
        mockSubject.setId(10L);

        Test mockTest = new Test();
        mockTest.setId(1L);
        mockTest.setTitle("Test Title");
        mockTest.setSubject(mockSubject);

        return mockTest;
    }
}
