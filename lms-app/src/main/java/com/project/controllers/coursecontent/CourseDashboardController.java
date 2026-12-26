package com.project.controllers.coursecontent;

import com.project.dto.subjects.ConfigureGroupsDto;
import com.project.dto.subjects.CourseContentDto;
import com.project.models.enums.ContentStatus;
import com.project.services.coursecontent.CourseDashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Веб-контроллер стартовой панели управления курсом.
 * <p>
 * Обеспечивает отображение главного дашборда предмета, управление статусом
 * публикации и настройку доступа для учебных групп.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/course-content")
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
public class CourseDashboardController {

    private final CourseDashboardService courseDashboardService;

    /**
     * Отображает главную панель управления содержимым предмета.
     * <p>
     * Загружает агрегированную статистику по лекциям, тестам и лабам.
     *
     * @param subjectId уникальный идентификатор предмета.
     * @param model     объект для передачи данных в представление.
     * @param auth      объект аутентификации текущего пользователя.
     * @return имя представления панели управления "course-content/index".
     */
    @GetMapping
    public String index(@RequestParam Long subjectId, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested course content dashboard for subject ID: {}", email, subjectId);

        if (!courseDashboardService.hasAccessBySubject(subjectId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to view subject ID: {}", email, subjectId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        CourseContentDto contentModel = courseDashboardService.getCourseContentDto(subjectId);
        model.addAttribute("contentModel", contentModel);
        model.addAttribute("isAdmin", isAdmin);

        log.info("Successfully loaded course dashboard for subject ID: {}", subjectId);
        return "course-content/index";
    }

    /**
     * Изменяет статус публикации предмета (Черновик/Опубликован).
     * <p>
     * Включает проверку наличия обязательного контента перед публикацией.
     *
     * @param subjectId идентификатор предмета.
     * @param status    новый статус публикации.
     * @param ra        атрибуты для передачи сообщений об ошибках через редирект.
     * @param auth      объект аутентификации текущего пользователя.
     * @return редирект на главную страницу управления курсом.
     */
    @PostMapping("/change-subject-status")
    public String changeSubjectStatus(@RequestParam Long subjectId,
                                      @RequestParam ContentStatus status,
                                      RedirectAttributes ra,
                                      Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated status change to {} for subject ID: {}", email, status, subjectId);

        if (!courseDashboardService.hasAccessBySubject(subjectId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to change status of subject ID: {}", email, subjectId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        if (status == ContentStatus.PUBLISHED) {
            List<String> errors = courseDashboardService.validateSubjectForPublishing(subjectId);
            if (!errors.isEmpty()) {
                log.warn("Publishing failed for subject ID: {}. Validation errors: {}", subjectId, errors);
                ra.addFlashAttribute("subjectStatusError", "Нельзя опубликовать предмет: " + String.join(", ", errors) + ".");
                return "redirect:/course-content?subjectId=" + subjectId;
            }
        }

        courseDashboardService.changeSubjectStatus(subjectId, status);
        log.info("User [{}] successfully changed status of subject ID: {} to {}", email, subjectId, status);
        return "redirect:/course-content?subjectId=" + subjectId;
    }

    /**
     * Обновляет список групп студентов, которым доступен данный предмет.
     * <p>
     * Сохраняет выбранные идентификаторы групп через сервисный слой.
     *
     * @param dto  объект передачи данных с выбранными идентификаторами групп.
     * @param auth объект аутентификации текущего пользователя.
     * @return редирект на главную страницу управления курсом.
     */
    @PostMapping("/update-groups")
    public String updateGroups(@ModelAttribute ConfigureGroupsDto dto, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated group update for subject ID: {}", email, dto.getSubjectId());

        if (!courseDashboardService.hasAccessBySubject(dto.getSubjectId(), email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to update groups for subject ID: {}", email, dto.getSubjectId());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        courseDashboardService.updateSubjectGroups(dto.getSubjectId(), dto.getSelectedGroupIds());
        log.info("User [{}] successfully updated groups for subject ID: {}", email, dto.getSubjectId());

        return "redirect:/course-content?subjectId=" + dto.getSubjectId();
    }
}
