package com.project.controllers.api;

import com.project.dto.api.AnswersDto;
import com.project.dto.api.AttemptDto;
import com.project.dto.api.AttemptResultDto;
import com.project.dto.api.TestPageDto;
import com.project.services.subject.SubjectTestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Прохождение тестов для интерфейса на React.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TestApiController {

    private final SubjectTestService testService;

    @GetMapping("/tests/{id}")
    public TestPageDto getTest(@PathVariable Long id, Authentication auth) {
        return testService.getTestPage(id, auth.getName());
    }

    /**
     * Начинает попытку. Отдельный запрос нужен, чтобы попытка не тратилась от простого перехода по ссылке.
     */
    @PostMapping("/tests/{id}/attempt")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void startAttempt(@PathVariable Long id, Authentication auth) {
        testService.startAttempt(id, auth.getName());
    }

    /**
     * Возвращает вопросы начатой попытки или код 409, если её нет.
     */
    @GetMapping("/tests/{id}/attempt")
    public AttemptDto getAttempt(@PathVariable Long id, Authentication auth) {
        return testService.getAttempt(id, auth.getName());
    }

    /**
     * Сохраняет изменённые ответы по ходу попытки. Код 409 — попытка уже закончилась.
     */
    @PatchMapping("/attempts/{id}/answers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveAnswers(@PathVariable Long id, @RequestBody AnswersDto dto, Authentication auth) {
        testService.saveAnswers(id, dto.answers(), auth.getName());
    }

    /**
     * Завершает попытку. Повторный запрос возвращает тот же результат.
     */
    @PostMapping("/attempts/{id}/result")
    public AttemptResultDto submit(@PathVariable Long id, @RequestBody AnswersDto dto, Authentication auth) {
        return testService.submit(id, dto.answers(), auth.getName());
    }

    @GetMapping("/attempts/{id}/result")
    public AttemptResultDto getResult(@PathVariable Long id, Authentication auth) {
        return testService.getResult(id, auth.getName());
    }

    @ExceptionHandler(SecurityException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    void denyAccess() {
        // Кода достаточно: объяснение показывает интерфейс.
    }

    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail rejectAttempt(IllegalStateException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }
}
