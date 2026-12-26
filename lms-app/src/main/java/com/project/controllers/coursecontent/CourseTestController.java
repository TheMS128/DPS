package com.project.controllers.coursecontent;

import com.project.dto.course.tests.TestDto;
import com.project.models.enums.ContentStatus;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.CourseTestService;
import com.project.services.report.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Веб-контроллер управления тестами и статистикой тестирования.
 * <p>
 * Обеспечивает работу с метаданными тестов, их публикацией,
 * а также экспорт результатов прохождения в форматы отчетов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/course-content")
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
@RequiredArgsConstructor
public class CourseTestController {

    private final CourseTestService testService;
    private final CourseDashboardService dashboardService;
    private final ReportService reportService;

    /**
     * Отображает страницу управления тестами в рамках предмета.
     *
     * @param subjectId уникальный идентификатор предмета.
     * @param model     объект для передачи данных в представление.
     * @param auth      объект аутентификации текущего пользователя.
     * @return имя представления для управления тестами.
     */
    @GetMapping("/tests")
    public String manageTests(@RequestParam Long subjectId, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested tests management view for subject ID: {}", email, subjectId);

        if (!dashboardService.hasAccessBySubject(subjectId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to view tests for subject ID: {}", email, subjectId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("subject", dashboardService.getSubjectById(subjectId));
        model.addAttribute("questionCounts", testService.getTestQuestionCounts(subjectId));

        return "course-content/test/manage";
    }

    /**
     * Отображает форму создания нового теста.
     *
     * @param subjectId уникальный идентификатор предмета.
     * @param sectionId раздел для нового элемента или {@code null}.
     * @param model     объект для передачи DTO в представление.
     * @param auth      объект аутентификации текущего пользователя.
     * @return имя представления с формой создания теста.
     */
    @GetMapping("/test/create")
    public String createTest(@RequestParam Long subjectId,
                             @RequestParam(required = false) Long sectionId,
                             Model model,
                             Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested test creation form for subject ID: {}", email, subjectId);

        if (!dashboardService.hasAccessBySubject(subjectId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to access test creation form for subject ID: {}", email, subjectId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        TestDto dto = new TestDto();
        dto.setSubjectId(subjectId);
        dto.setSectionId(sectionId);
        model.addAttribute("testDto", dto);
        return "course-content/test/create";
    }

    /**
     * Обрабатывает запрос на сохранение нового теста.
     *
     * @param dto    DTO с параметрами нового теста.
     * @param result результаты валидации формы.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на список тестов предмета.
     */
    @PostMapping("/test/create")
    public String createTest(@Valid @ModelAttribute("testDto") TestDto dto, BindingResult result, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated test creation for subject ID: {}", email, dto.getSubjectId());

        if (!dashboardService.hasAccessBySubject(dto.getSubjectId(), email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to create test for subject ID: {}", email, dto.getSubjectId());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        if (result.hasErrors()) {
            log.warn("Validation errors occurred during test creation by user [{}]", email);
            return "course-content/test/create";
        }

        testService.createTest(dto);
        log.info("User [{}] successfully created test for subject ID: {}", email, dto.getSubjectId());

        return dto.getSectionId() == null
                ? "redirect:/course-content/tests?subjectId=" + dto.getSubjectId()
                : "redirect:/course-content/sections?subjectId=" + dto.getSubjectId() + "#section-" + dto.getSectionId();
    }

    /**
     * Отображает форму редактирования параметров теста.
     *
     * @param id    уникальный идентификатор теста.
     * @param model объект для передачи данных теста в представление.
     * @param auth  объект аутентификации текущего пользователя.
     * @return имя представления с формой редактирования теста.
     */
    @GetMapping("/test/edit")
    public String editTest(@RequestParam Long id, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested test edit form for test ID: {}", email, id);

        if (!testService.hasAccessByTest(id, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to edit test ID: {}", email, id);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("testDto", testService.getTestEditDto(id));
        return "course-content/test/edit";
    }

    /**
     * Обрабатывает обновление параметров существующего теста.
     *
     * @param dto    DTO с обновленными параметрами.
     * @param result результаты валидации формы.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на список тестов предмета.
     */
    @PostMapping("/test/edit")
    public String editTest(@Valid @ModelAttribute("testDto") TestDto dto, BindingResult result, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated test update for test ID: {}", email, dto.getId());

        if (!testService.hasAccessByTest(dto.getId(), email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to update test ID: {}", email, dto.getId());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        if (dto.getStatus() == ContentStatus.PUBLISHED) {
            List<String> publishErrors = testService.validateTestForPublishing(dto.getId());
            if (!publishErrors.isEmpty()) {
                log.warn("Test validation failed during edit for test ID: {}. Errors: {}", dto.getId(), publishErrors);
                result.rejectValue("status", "err", publishErrors.get(0));
            }
        }

        if (result.hasErrors()) {
            log.warn("Validation errors occurred during test update by user [{}]", email);
            return "course-content/test/edit";
        }

        Long subjectId = testService.updateTest(dto);
        log.info("User [{}] successfully updated test ID: {}", email, dto.getId());

        return "redirect:/course-content/tests?subjectId=" + subjectId;
    }

    /**
     * Обрабатывает запрос на удаление теста из системы.
     *
     * @param id   уникальный идентификатор теста.
     * @param auth объект аутентификации текущего пользователя.
     * @return редирект на список тестов предмета.
     */
    @PostMapping("/test/delete")
    public String deleteTest(@RequestParam Long id, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated deletion of test ID: {}", email, id);

        if (!testService.hasAccessByTest(id, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to delete test ID: {}", email, id);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        Long subjectId = testService.deleteTest(id);
        log.info("User [{}] successfully deleted test ID: {}", email, id);

        return "redirect:/course-content/tests?subjectId=" + subjectId;
    }

    /**
     * Изменяет статус видимости отдельного теста (Опубликован/Скрыт).
     *
     * @param testId    уникальный идентификатор теста.
     * @param newStatus новый целевой статус контента.
     * @param ra        объект для передачи флэш-сообщений об ошибках при редиректе.
     * @param auth      объект аутентификации текущего пользователя.
     * @return редирект на страницу управления тестами предмета.
     */
    @PostMapping("/test/change-status")
    public String changeTestStatus(@RequestParam Long testId,
                                   @RequestParam("newStatus") ContentStatus newStatus,
                                   RedirectAttributes ra,
                                   Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated status change to {} for test ID: {}", email, newStatus, testId);

        if (!testService.hasAccessByTest(testId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to change status of test ID: {}", email, testId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        if (newStatus == ContentStatus.PUBLISHED) {
            List<String> errors = testService.validateTestForPublishing(testId);
            if (!errors.isEmpty()) {
                log.warn("Publishing failed for test ID: {}. Validation errors: {}", testId, errors);
                ra.addFlashAttribute("errorMessage", "Ошибка: " + String.join(" ", errors));
                Long subjectId = testService.getTestById(testId).getSubject().getId();
                return "redirect:/course-content/tests?subjectId=" + subjectId;
            }
        }

        Long subjectId = testService.changeTestStatus(testId, newStatus);
        log.info("User [{}] successfully changed status of test ID: {} to {}", email, testId, newStatus);

        return "redirect:/course-content/tests?subjectId=" + subjectId;
    }

    /**
     * Обрабатывает изменение типа значимости теста (Обязательный/Дополнительный) из таблицы.
     *
     * @param testId      идентификатор теста.
     * @param isMandatory новый статус обязательности.
     * @param auth        объект аутентификации текущего пользователя.
     * @return редирект на страницу управления тестами.
     */
    @PostMapping("/test/change-mandatory")
    public String changeTestMandatoryStatus(@RequestParam Long testId, @RequestParam Boolean isMandatory, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated mandatory status change to {} for test ID: {}", email, isMandatory, testId);

        if (!testService.hasAccessByTest(testId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to change mandatory status of test ID: {}", email, testId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        Long subjectId = testService.changeTestMandatoryStatus(testId, isMandatory);
        log.info("User [{}] successfully changed mandatory status of test ID: {} to {}", email, testId, isMandatory);

        return "redirect:/course-content/tests?subjectId=" + subjectId;
    }

    /**
     * Формирует и отображает статистику прохождения теста студентами.
     *
     * @param testId уникальный идентификатор теста.
     * @param model  объект для передачи агрегированных данных в представление.
     * @param auth   объект аутентификации текущего пользователя.
     * @return имя представления со статистикой прохождения.
     */
    @GetMapping("/test/stats")
    public String testStats(@RequestParam Long testId, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested stats view for test ID: {}", email, testId);

        if (!testService.hasAccessByTest(testId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to view stats for test ID: {}", email, testId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("statsModel", testService.getTestStats(testId));
        return "course-content/test/stats";
    }

    /**
     * Экспорт результатов конкретного теста в формат XLSX.
     *
     * @param testId идентификатор тестирования.
     * @param auth   объект аутентификации текущего пользователя.
     * @return бинарные данные файла с соответствующими заголовками.
     */
    @GetMapping("/test/export-results")
    public ResponseEntity<byte[]> exportTestResults(@RequestParam Long testId, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested export of test results for test ID: {}", email, testId);

        if (!testService.hasAccessByTest(testId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to export test results for test ID: {}", email, testId);
            return ResponseEntity.status(403).build();
        }

        byte[] data = reportService.generateTestResultsExcel(testId);
        String encodedFilename = java.net.URLEncoder.encode("Результаты_Теста.xlsx", java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");

        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.set(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedFilename);

        log.info("User [{}] successfully exported test results for test ID: {}", email, testId);
        return new org.springframework.http.ResponseEntity<>(data, headers, org.springframework.http.HttpStatus.OK);
    }
}
