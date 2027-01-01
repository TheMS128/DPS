package com.project.controllers.api;

import com.project.dto.api.QuestionEditDto;
import com.project.dto.api.QuestionFormDto;
import com.project.dto.api.TestFormDto;
import com.project.dto.api.TestResultsDto;
import com.project.dto.api.TestSettingsDto;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.CourseQuestionService;
import com.project.services.coursecontent.CourseTestService;
import com.project.services.coursecontent.TestEditorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Управление тестами и вопросами: преподаватель меняет тесты своих предметов, администратор — любых.
 * Ответы содержат верные варианты, поэтому студентам эти адреса закрыты.
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
public class TestEditorApiController {

    private final TestEditorService editorService;
    private final CourseTestService testService;
    private final CourseQuestionService questionService;
    private final CourseDashboardService dashboardService;

    @PostMapping("/subjects/{id}/tests")
    @ResponseStatus(HttpStatus.CREATED)
    public TestSettingsDto createTest(@PathVariable Long id, @RequestBody TestFormDto form, Authentication auth) {
        check(dashboardService.hasAccessBySubject(id, auth.getName(), isAdmin(auth)));
        Long testId = editorService.create(id, form);
        log.info("User [{}] created test ID: {}", auth.getName(), testId);
        return editorService.getSettings(testId);
    }

    @GetMapping("/tests/{id}/settings")
    public TestSettingsDto getSettings(@PathVariable Long id, Authentication auth) {
        checkTest(id, auth);
        return editorService.getSettings(id);
    }

    @GetMapping("/tests/{id}/results")
    public TestResultsDto getResults(@PathVariable Long id, Authentication auth) {
        checkTest(id, auth);
        return editorService.getResults(id);
    }

    @PutMapping("/tests/{id}/settings")
    public TestSettingsDto updateSettings(@PathVariable Long id, @RequestBody TestFormDto form, Authentication auth) {
        checkTest(id, auth);
        editorService.update(id, form);
        log.info("User [{}] updated test ID: {}", auth.getName(), id);
        return editorService.getSettings(id);
    }

    @DeleteMapping("/tests/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTest(@PathVariable Long id, Authentication auth) {
        checkTest(id, auth);
        editorService.delete(id);
        log.info("User [{}] deleted test ID: {}", auth.getName(), id);
    }

    @PostMapping("/tests/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionEditDto createQuestion(@PathVariable Long id, @RequestBody QuestionFormDto form, Authentication auth) {
        checkTest(id, auth);
        Long questionId = questionService.createQuestion(id, form);
        log.info("User [{}] created question ID: {}", auth.getName(), questionId);
        return questionService.getQuestion(questionId);
    }

    @GetMapping("/questions/{id}")
    public QuestionEditDto getQuestion(@PathVariable Long id, Authentication auth) {
        checkQuestion(id, auth);
        return questionService.getQuestion(id);
    }

    @PutMapping("/questions/{id}")
    public QuestionEditDto updateQuestion(@PathVariable Long id, @RequestBody QuestionFormDto form, Authentication auth) {
        checkQuestion(id, auth);
        questionService.updateQuestion(id, form);
        log.info("User [{}] updated question ID: {}", auth.getName(), id);
        return questionService.getQuestion(id);
    }

    @DeleteMapping("/questions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteQuestion(@PathVariable Long id, Authentication auth) {
        checkQuestion(id, auth);
        questionService.deleteQuestion(id);
        log.info("User [{}] deleted question ID: {}", auth.getName(), id);
    }

    private void checkTest(Long testId, Authentication auth) {
        check(testService.hasAccessByTest(testId, auth.getName(), isAdmin(auth)));
    }

    private void checkQuestion(Long questionId, Authentication auth) {
        check(questionService.hasAccessByQuestion(questionId, auth.getName(), isAdmin(auth)));
    }

    private static void check(boolean allowed) {
        if (!allowed) {
            throw new AccessDeniedException("Нет прав на этот тест");
        }
    }

    private static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail rejectInput(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail rejectAction(IllegalStateException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }
}
