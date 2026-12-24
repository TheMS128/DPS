package com.project.controllers.gradebook;

import com.project.dto.subjects.AdjustGradeDto;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.gradebook.GradebookService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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

        if (result.hasErrors() || dto.getTeacherComment().trim().isEmpty()) {
            log.warn("Grade adjustment failed due to validation errors for student ID: {}", dto.getStudentId());
            ra.addFlashAttribute("errorMessage", "Ошибка: Введите балл и обязательный комментарий!");
            return "redirect:/course-content/gradebook?subjectId=" + dto.getSubjectId();
        }

        try {
            gradebookService.adjustGrade(dto, auth.getName());
            ra.addFlashAttribute("successMessage", "Оценка успешно скорректирована.");
            log.info("User [{}] successfully adjusted grade for student ID: {}", auth.getName(), dto.getStudentId());
        } catch (IllegalStateException ex) {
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
     * @param auth      объект текущей сессии.
     * @return редирект на ведомость.
     */
    @PostMapping("/sign")
    public String signGrade(@RequestParam Long subjectId, @RequestParam String studentId, Authentication auth) {
        log.info("User [{}] initiated grade signing for student ID: {} in subject ID: {}", auth.getName(), studentId, subjectId);

        gradebookService.signGrade(subjectId, studentId, auth.getName());

        log.info("User [{}] successfully signed grade for student ID: {}", auth.getName(), studentId);
        return "redirect:/course-content/gradebook?subjectId=" + subjectId;
    }
}
