package com.project.controllers.subject;

import com.project.dto.course.tests.StartTestDto;
import com.project.dto.course.tests.SubmitTestDto;
import com.project.dto.course.tests.TakeTestDto;
import com.project.models.TestAttempt;
import com.project.services.subject.SubjectTestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Веб-контроллер для прохождения тестов студентами.
 * <p>
 * Управляет логикой инициализации попыток тестирования,
 * приемом ответов и отображением итоговых результатов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/subjects")
public class SubjectTestController {

    private final SubjectTestService subjectTestService;

    /**
     * Отображает стартовую страницу теста с информацией о правилах и попытках.
     * <p>
     * Вытягивает метаданные теста и проверяет оставшиеся лимиты попыток студента.
     *
     * @param testId уникальный идентификатор теста.
     * @param model  объект для передачи данных в представление.
     * @param auth   объект аутентификации текущего пользователя.
     * @return имя представления начала теста "subject/start-test".
     */
    @GetMapping("/start-test")
    public String startTest(@RequestParam Long testId, Model model, Authentication auth) {
        log.info("User [{}] requested start page for test ID: {}", auth.getName(), testId);

        try {
            StartTestDto dto = subjectTestService.getStartTestInfo(testId, auth.getName());
            model.addAttribute("test", dto.getTest());
            model.addAttribute("attemptsUsed", dto.getAttemptsUsed());
            model.addAttribute("canTake", dto.isCanTake());
            model.addAttribute("hasActiveAttempt", dto.isHasActiveAttempt());
            model.addAttribute("pastAttempts", dto.getPastAttempts());

            log.info("Successfully loaded start page for test ID: {} for user [{}]", testId, auth.getName());
            return "subject/start-test";
        } catch (SecurityException ex) {
            log.warn("User [{}] is not allowed to start test ID: {}. Reason: {}", auth.getName(), testId, ex.getMessage());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
    }

    /**
     * Начинает попытку. Отдельный POST нужен, чтобы попытка не тратилась от простого перехода по ссылке.
     *
     * @param testId идентификатор теста.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на страницу прохождения или обратно на стартовую, если начать нельзя.
     */
    @PostMapping("/start-test")
    public String startAttempt(@RequestParam Long testId, Authentication auth) {
        log.info("User [{}] is starting test ID: {}", auth.getName(), testId);
        try {
            subjectTestService.startAttempt(testId, auth.getName());
            return "redirect:/subjects/take-test?testId=" + testId;
        } catch (IllegalStateException ex) {
            return "redirect:/subjects/start-test?testId=" + testId;
        } catch (SecurityException ex) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
    }

    /**
     * Инициализирует или возобновляет попытку прохождения теста.
     * <p>
     * Запускает таймер и формирует список вопросов, скрывая
     * эталонные ответы от студента на уровне DTO.
     *
     * @param testId уникальный идентификатор теста.
     * @param model  объект для передачи данных в представление.
     * @param auth   объект аутентификации текущего пользователя.
     * @return имя представления прохождения теста "subject/take-test" или редирект на стартовую страницу, если попытка не начата.
     */
    @GetMapping("/take-test")
    public String takeTest(@RequestParam Long testId, Model model, Authentication auth) {
        log.info("User [{}] is entering test attempt for test ID: {}", auth.getName(), testId);

        try {
            TakeTestDto takeTestDto = subjectTestService.prepareTakeTest(testId, auth.getName());
            model.addAttribute("takeTestDto", takeTestDto);

            log.info("Successfully initiated test session for user [{}] on test ID: {}", auth.getName(), testId);
            return "subject/take-test";
        } catch (IllegalStateException ex) {
            return "redirect:/subjects/start-test?testId=" + testId;
        } catch (SecurityException ex) {
            log.warn("Access violation for user [{}] on test ID: {}. Reason: {}", auth.getName(), testId, ex.getMessage());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
    }

    /**
     * Сохраняет ответы по ходу попытки. Запрос отправляет скрипт страницы, поэтому в ответе только код.
     *
     * @param dto  изменённые ответы.
     * @param auth объект аутентификации текущего пользователя.
     * @return 204, если ответы сохранены, или 409, если попытка уже закончилась.
     */
    @PostMapping("/save-answers")
    public ResponseEntity<Void> saveAnswers(@ModelAttribute SubmitTestDto dto, Authentication auth) {
        boolean saved = subjectTestService.saveAnswers(dto, auth.getName());
        return ResponseEntity.status(saved ? HttpStatus.NO_CONTENT : HttpStatus.CONFLICT).build();
    }

    /**
     * Обрабатывает завершение теста и выполняет расчет итогового результата.
     * <p>
     * Принимает коллекцию выбранных вариантов и введенных текстовых ответов
     * от клиента и отправляет их в сервис для сверки с эталоном.
     *
     * @param dto  DTO с ответами пользователя.
     * @param auth объект аутентификации текущего пользователя.
     * @return редирект на страницу отображения результата.
     */
    @PostMapping("/submit-test")
    public String submitTest(@ModelAttribute SubmitTestDto dto, Authentication auth) {
        log.info("User [{}] submitted test for calculation. Attempt ID: {}", auth.getName(), dto.getTestAttemptId());

        Long attemptId = subjectTestService.submitAndCalculateTest(dto, auth.getName());

        log.info("Calculation completed for attempt ID: {} (User: [{}])", attemptId, auth.getName());
        return "redirect:/subjects/test-result?attemptId=" + attemptId;
    }

    /**
     * Отображает результат завершенной попытки тестирования.
     * <p>
     * Вытягивает сохраненный в базе данных результат по ID попытки.
     *
     * @param attemptId уникальный идентификатор попытки.
     * @param model     объект для передачи данных в представление.
     * @param auth      объект аутентификации текущего пользователя.
     * @return имя представления результата теста "subject/result-test".
     */
    @GetMapping("/test-result")
    public String testResult(@RequestParam Long attemptId, Model model, Authentication auth) {
        log.info("User [{}] requested result for attempt ID: {}", auth.getName(), attemptId);

        TestAttempt attempt = subjectTestService.getTestResult(attemptId, auth.getName());
        model.addAttribute("attempt", attempt);

        log.info("Successfully loaded result for attempt ID: {} for user [{}]", attemptId, auth.getName());
        return "subject/result-test";
    }
}
