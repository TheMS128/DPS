package com.project.controllers.coursecontent;

import com.project.models.Subject;
import com.project.models.enums.ContentStatus;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.CourseSectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Редактирование разделов курса: порядок, видимость и размещение элементов.
 */
@Slf4j
@Controller
@RequestMapping("/course-content")
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
@RequiredArgsConstructor
public class CourseSectionController {

    private final CourseSectionService sectionService;
    private final CourseDashboardService dashboardService;

    @GetMapping("/sections")
    public String sections(@RequestParam Long subjectId, Model model, Authentication auth) {
        if (!hasAccess(subjectId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
        Subject subject = dashboardService.getSubjectById(subjectId);
        model.addAttribute("subject", subject);
        model.addAttribute("sections", sectionService.getSections(subject, false));
        return "course-content/sections";
    }

    @PostMapping("/section/create")
    public String create(@RequestParam Long subjectId, @RequestParam String title, RedirectAttributes ra, Authentication auth) {
        return change(subjectId, null, ra, auth, () -> sectionService.createSection(subjectId, title));
    }

    @PostMapping("/section/rename")
    public String rename(@RequestParam Long id, @RequestParam String title, RedirectAttributes ra, Authentication auth) {
        return change(sectionService.getSubjectIdBySection(id), id, ra, auth, () -> sectionService.renameSection(id, title));
    }

    @PostMapping("/section/change-status")
    public String changeStatus(@RequestParam Long id,
                               @RequestParam ContentStatus status,
                               RedirectAttributes ra,
                               Authentication auth) {
        return change(sectionService.getSubjectIdBySection(id), id, ra, auth,
                () -> sectionService.changeSectionStatus(id, status));
    }

    @PostMapping("/section/move")
    public String move(@RequestParam Long id, @RequestParam boolean up, RedirectAttributes ra, Authentication auth) {
        return change(sectionService.getSubjectIdBySection(id), id, ra, auth, () -> sectionService.moveSection(id, up));
    }

    @PostMapping("/section/delete")
    public String delete(@RequestParam Long id, RedirectAttributes ra, Authentication auth) {
        return change(sectionService.getSubjectIdBySection(id), null, ra, auth, () -> sectionService.deleteSection(id));
    }

    @PostMapping("/section/item/move")
    public String moveItem(@RequestParam Long id,
                           @RequestParam Long sectionId,
                           @RequestParam boolean up,
                           RedirectAttributes ra,
                           Authentication auth) {
        return change(sectionService.getSubjectIdByItem(id), sectionId, ra, auth, () -> sectionService.moveItem(id, up));
    }

    @PostMapping("/section/item/change-section")
    public String changeItemSection(@RequestParam Long id,
                                    @RequestParam Long sectionId,
                                    RedirectAttributes ra,
                                    Authentication auth) {
        return change(sectionService.getSubjectIdByItem(id), sectionId, ra, auth,
                () -> sectionService.moveItemToSection(id, sectionId));
    }

    /**
     * Проверяет права на предмет, выполняет изменение и возвращает к странице разделов.
     *
     * @param sectionId раздел, к которому прокрутить страницу, или {@code null}
     */
    private String change(Long subjectId, Long sectionId, RedirectAttributes ra, Authentication auth, Runnable action) {
        if (!hasAccess(subjectId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
        try {
            action.run();
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/course-content/sections?subjectId=" + subjectId;
        }
        return "redirect:/course-content/sections?subjectId=" + subjectId + (sectionId == null ? "" : "#section-" + sectionId);
    }

    private boolean hasAccess(Long subjectId, Authentication auth) {
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
        boolean allowed = dashboardService.hasAccessBySubject(subjectId, auth.getName(), isAdmin);
        if (!allowed) {
            log.warn("Access denied for user [{}] to sections of subject ID: {}", auth.getName(), subjectId);
        }
        return allowed;
    }
}
