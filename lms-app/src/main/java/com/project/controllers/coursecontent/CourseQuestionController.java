package com.project.controllers.coursecontent;

import com.project.dto.course.tests.QuestionDto;
import com.project.services.coursecontent.CourseQuestionService;
import com.project.services.coursecontent.CourseTestService;
import com.project.services.question.QuestionImportException;
import com.project.services.question.QuestionImportReader;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Веб-контроллер управления тестовыми вопросами.
 * <p>
 * Обеспечивает создание, редактирование и удаление вопросов
 * и вариантов ответов внутри конкретного теста.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/course-content")
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
@RequiredArgsConstructor
public class CourseQuestionController {

    private final CourseQuestionService questionService;
    private final CourseTestService testService;

    /**
     * Отображает страницу управления вопросами внутри выбранного теста.
     *
     * @param testId уникальный идентификатор теста.
     * @param model  объект для передачи данных в представление.
     * @param auth   объект аутентификации текущего пользователя.
     * @return имя представления со списком вопросов.
     */
    @GetMapping("/test/questions")
    public String manageQuestions(@RequestParam Long testId, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested questions management view for test ID: {}", email, testId);

        if (!testService.hasAccessByTest(testId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to view questions for test ID: {}", email, testId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("test", testService.getTestById(testId));
        return "course-content/test/questions";
    }

    /**
     * Отображает форму создания нового вопроса для теста.
     *
     * @param testId уникальный идентификатор теста.
     * @param model  объект для передачи DTO в представление.
     * @param auth   объект аутентификации текущего пользователя.
     * @return имя представления с формой создания вопроса.
     */
    @GetMapping("/test/question-create")
    public String createQuestion(@RequestParam Long testId, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested question creation form for test ID: {}", email, testId);

        if (!testService.hasAccessByTest(testId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to access question creation form for test ID: {}", email, testId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("questionDto", questionService.getNewQuestionDto(testId));
        return "course-content/test/question-create";
    }

    /**
     * Обрабатывает запрос на сохранение нового вопроса и его вариантов ответа.
     *
     * @param dto    DTO с данными вопроса.
     * @param result результаты валидации формы и логики ответов.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на список вопросов теста.
     */
    @PostMapping("/test/question-create")
    public String createQuestion(@Valid @ModelAttribute("questionDto") QuestionDto dto, BindingResult result, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated question creation for test ID: {}", email, dto.getTestId());

        if (!testService.hasAccessByTest(dto.getTestId(), email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to create question for test ID: {}", email, dto.getTestId());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        List<String> logicErrors = questionService.validateQuestionDto(dto);
        for (String err : logicErrors) {
            result.reject("err", err);
        }

        if (result.hasErrors()) {
            log.warn("Validation errors occurred during question creation by user [{}]", email);
            return "course-content/test/question-create";
        }

        questionService.createQuestion(dto);
        log.info("User [{}] successfully created question for test ID: {}", email, dto.getTestId());

        return "redirect:/course-content/test/questions?testId=" + dto.getTestId();
    }

    /**
     * Отображает форму импорта вопросов из JSON-файла.
     *
     * @param testId уникальный идентификатор теста.
     * @param model  объект для передачи данных в представление.
     * @param auth   объект аутентификации текущего пользователя.
     * @return имя представления с формой импорта.
     */
    @GetMapping("/test/question-import")
    public String importQuestions(@RequestParam Long testId, Model model, Authentication auth) {
        if (!hasAccessByTest(testId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("importTestId", testId);
        return "course-content/test/question-import";
    }

    /**
     * Добавляет в тест вопросы из JSON-файла. При любой ошибке не добавляет ничего и показывает список ошибок.
     *
     * @param testId уникальный идентификатор теста.
     * @param file   файл с вопросами.
     * @param model  объект для передачи данных в представление.
     * @param ra     атрибуты для сообщения после редиректа.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на список вопросов теста или форма импорта с ошибками.
     */
    @PostMapping("/test/question-import")
    public String importQuestions(@RequestParam Long testId,
                                  @RequestParam MultipartFile file,
                                  Model model,
                                  RedirectAttributes ra,
                                  Authentication auth) throws IOException {
        if (!hasAccessByTest(testId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        try (InputStream content = file.getInputStream()) {
            // Лишний байт сообщает о превышении размера, не загружая в память весь файл.
            int count = questionService.importQuestions(testId, content.readNBytes(QuestionImportReader.MAX_FILE_SIZE + 1));
            ra.addFlashAttribute("successMessage", "Добавлено вопросов: " + count);
            return "redirect:/course-content/test/questions?testId=" + testId;
        } catch (QuestionImportException e) {
            log.warn("Question import to test ID: {} rejected for user [{}], errors: {}", testId, auth.getName(), e.getErrors().size());
            model.addAttribute("importTestId", testId);
            model.addAttribute("importErrors", e.getErrors());
            return "course-content/test/question-import";
        }
    }

    /**
     * Отображает форму редактирования существующего вопроса.
     *
     * @param id    уникальный идентификатор вопроса.
     * @param model объект для передачи DTO в представление.
     * @param auth  объект аутентификации текущего пользователя.
     * @return имя представления с формой редактирования вопроса.
     */
    @GetMapping("/test/question-edit")
    public String editQuestion(@RequestParam Long id, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested question edit form for question ID: {}", email, id);

        if (!questionService.hasAccessByQuestion(id, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to edit question ID: {}", email, id);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("questionDto", questionService.getQuestionEditDto(id));
        return "course-content/test/question-edit";
    }

    /**
     * Обрабатывает обновление данных вопроса и его вариантов ответа.
     *
     * @param dto    DTO с обновленными данными.
     * @param result результаты валидации формы.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на список вопросов теста.
     */
    @PostMapping("/test/question-edit")
    public String editQuestion(@Valid @ModelAttribute("questionDto") QuestionDto dto, BindingResult result, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated question update for question ID: {}", email, dto.getId());

        if (!questionService.hasAccessByQuestion(dto.getId(), email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to update question ID: {}", email, dto.getId());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        List<String> logicErrors = questionService.validateQuestionDto(dto);
        for (String err : logicErrors) {
            result.reject("err", err);
        }

        if (result.hasErrors()) {
            log.warn("Validation errors occurred during question update by user [{}]", email);
            return "course-content/test/question-edit";
        }

        Long testId = questionService.updateQuestion(dto);
        log.info("User [{}] successfully updated question ID: {}", email, dto.getId());

        return "redirect:/course-content/test/questions?testId=" + testId;
    }

    /**
     * Удаляет вопрос из теста.
     *
     * @param id   уникальный идентификатор вопроса.
     * @param auth объект аутентификации текущего пользователя.
     * @return редирект на список вопросов теста.
     */
    @PostMapping("/test/question-delete")
    public String deleteQuestion(@RequestParam Long id, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated deletion of question ID: {}", email, id);

        if (!questionService.hasAccessByQuestion(id, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to delete question ID: {}", email, id);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        Long testId = questionService.deleteQuestion(id);
        log.info("User [{}] successfully deleted question ID: {}", email, id);

        return "redirect:/course-content/test/questions?testId=" + testId;
    }

    private boolean hasAccessByTest(Long testId, Authentication auth) {
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
        boolean allowed = testService.hasAccessByTest(testId, auth.getName(), isAdmin);
        if (!allowed) {
            log.warn("Access denied for user [{}] attempting to import questions to test ID: {}", auth.getName(), testId);
        }
        return allowed;
    }
}
