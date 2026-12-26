package com.project.controllers.gradebook;

import com.project.dto.subjects.AdjustGradeDto;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.gradebook.GradebookService;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Контроллер для работы с электронной ведомостью курса.
 * <p>
 * Обеспечивает просмотр успеваемости, ручную корректировку оценок
 * и их финальное утверждение (подписание).
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/course-content/gradebook")
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
@RequiredArgsConstructor
public class GradebookController {

    private final GradebookService gradebookService;
    private final CourseDashboardService courseDashboardService;

    /**
     * Отображает электронную ведомость по предмету.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @param model     объект для передачи данных в представление.
     * @param auth      объект текущей сессии.
     * @return имя представления ведомости.
     */
    @GetMapping
    public String viewGradebook(@RequestParam Long subjectId, Model model, Authentication auth) {
        log.info("User [{}] requested gradebook view for subject ID: {}", auth.getName(), subjectId);

        if (!hasAccess(subjectId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("subject", courseDashboardService.getSubjectById(subjectId));
        model.addAttribute("rows", gradebookService.getGradebookRows(subjectId));

        return "course-content/gradebook/manage";
    }

    /**
     * Выполняет ручную корректировку итоговой оценки студента.
     * <p>
     *
     * @param dto    DTO с параметрами корректировки.
     * @param result результаты валидации.
     * @param ra     атрибуты для уведомлений.
     * @param auth   объект текущей сессии.
     * @return редирект на ведомость.
     */
    @PostMapping("/adjust")
    public String adjustGrade(@Valid @ModelAttribute AdjustGradeDto dto,
                              BindingResult result,
                              RedirectAttributes ra,
                              Authentication auth) {
        log.info("User [{}] initiated grade adjustment for student ID: {} in subject ID: {}",
                auth.getName(), dto.getStudentId(), dto.getSubjectId());

        if (!hasAccess(dto.getSubjectId(), auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        if (result.hasErrors() || dto.getTeacherComment().trim().isEmpty()) {
            log.warn("Grade adjustment failed due to validation errors for student ID: {}", dto.getStudentId());
            ra.addFlashAttribute("errorMessage", "Ошибка: Введите балл и обязательный комментарий!");
            return "redirect:/course-content/gradebook?subjectId=" + dto.getSubjectId();
        }

        try {
            gradebookService.adjustGrade(dto, auth.getName());
            ra.addFlashAttribute("successMessage", "Оценка успешно скорректирована.");
            log.info("User [{}] successfully adjusted grade for student ID: {}", auth.getName(), dto.getStudentId());
        } catch (IllegalStateException | IllegalArgumentException ex) {
            log.warn("Grade adjustment failed for student ID: {}. Reason: {}", dto.getStudentId(), ex.getMessage());
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/course-content/gradebook?subjectId=" + dto.getSubjectId();
    }

    /**
     * Утверждает (подписывает) итоговую оценку студента в ведомости.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @param studentId идентификатор студента.
     * @param ra        атрибуты для уведомлений.
     * @param auth      объект текущей сессии.
     * @return редирект на ведомость.
     */
    @PostMapping("/sign")
    public String signGrade(@RequestParam Long subjectId,
                            @RequestParam String studentId,
                            RedirectAttributes ra,
                            Authentication auth) {
        log.info("User [{}] initiated grade signing for student ID: {} in subject ID: {}", auth.getName(), studentId, subjectId);

        if (!hasAccess(subjectId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        try {
            gradebookService.signGrade(subjectId, studentId, auth.getName());
            log.info("User [{}] successfully signed grade for student ID: {}", auth.getName(), studentId);
        } catch (IllegalStateException ex) {
            log.warn("Grade signing failed for student ID: {}. Reason: {}", studentId, ex.getMessage());
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/course-content/gradebook?subjectId=" + subjectId;
    }

    private boolean hasAccess(Long subjectId, Authentication auth) {
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
        boolean allowed = courseDashboardService.hasAccessBySubject(subjectId, auth.getName(), isAdmin);
        if (!allowed) {
            log.warn("Access denied for user [{}] to gradebook of subject ID: {}", auth.getName(), subjectId);
        }
        return allowed;
    }
}
