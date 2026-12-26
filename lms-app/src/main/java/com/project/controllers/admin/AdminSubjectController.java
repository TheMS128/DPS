package com.project.controllers.admin;

import com.project.dto.admin.subject.CreateSubjectDto;
import com.project.dto.admin.subject.EditSubjectDto;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
import com.project.models.enums.SubjectType;
import com.project.services.admin.AdminGroupService;
import com.project.services.admin.AdminSubjectService;
import com.project.services.admin.AdminUserService;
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

import java.util.List;

/**
 * Веб-контроллер управления учебными предметами.
 * <p>
 * Обрабатывает маршрутизацию для создания, редактирования курсов,
 * управления статусами публикации и назначения прав доступа.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSubjectController {

    private final AdminSubjectService subjectService;
    private final AdminUserService userService;
    private final AdminGroupService groupService;

    /**
     * Отображает список предметов.
     *
     * @param searchString строка поиска (опционально).
     * @param model        модель для передачи списков в представление.
     * @return имя представления со списком предметов "admin/subject/manage".
     */
    @GetMapping({"/subjects", "/subject/manage"})
    public String manageSubjects(@RequestParam(value = "searchString", required = false) String searchString, Model model) {
        log.info("Requested subjects management view. Search filter applied: '{}'", searchString);
        model.addAttribute("subjectsList", subjectService.searchSubjects(searchString));
        model.addAttribute("teachersList", userService.getUsersByRole(Role.ROLE_TEACHER));
        model.addAttribute("groupsList", groupService.getAllGroups());
        return "admin/subject/manage";
    }

    /**
     * Отображает форму для создания нового предмета в системе.
     *
     * @param model модель для передачи пустого DTO.
     * @return имя представления формы "admin/subject/create".
     */
    @GetMapping("/subject/create")
    public String createSubject(Model model) {
        log.info("Requested subject creation form view");
        model.addAttribute("createSubjectDto", new CreateSubjectDto());
        model.addAttribute("availableTeachers", userService.getUsersByRole(Role.ROLE_TEACHER));
        model.addAttribute("availableGroups", groupService.getAllGroups());
        return "admin/subject/create";
    }

    /**
     * Создает новый учебный предмет.
     *
     * @param dto    DTO с параметрами нового предмета.
     * @param result результаты валидации DTO.
     * @param model  модель для возврата списков при ошибке.
     * @param auth   объект текущей аутентификации.
     * @return редирект на список предметов.
     */
    @PostMapping("/subject/create")
    public String createSubject(@Valid @ModelAttribute("createSubjectDto") CreateSubjectDto dto,
                                BindingResult result,
                                Model model,
                                Authentication auth) {
        log.info("Admin [{}] initiated subject creation with title: '{}'", auth.getName(), dto.getTitle());

        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to create subject due to validation errors", auth.getName());
            model.addAttribute("availableTeachers", userService.getUsersByRole(Role.ROLE_TEACHER));
            model.addAttribute("availableGroups", groupService.getAllGroups());
            return "admin/subject/create";
        }

        subjectService.createSubject(dto);
        log.info("Admin [{}] successfully created subject: '{}'", auth.getName(), dto.getTitle());
        return "redirect:/admin/subjects";
    }

    /**
     * Отображает форму редактирования метаданных предмета.
     *
     * @param id    идентификатор предмета.
     * @param model модель для передачи заполненного DTO.
     * @return имя представления "admin/subject/edit".
     */
    @GetMapping("/subject/edit")
    public String editSubject(@RequestParam("id") Long id, Model model) {
        log.info("Requested subject edit form view for subject ID: {}", id);
        model.addAttribute("editSubjectDto", subjectService.getSubjectEditDto(id));
        model.addAttribute("availableTeachers", userService.getUsersByRole(Role.ROLE_TEACHER));
        model.addAttribute("availableGroups", groupService.getAllGroups());
        return "admin/subject/edit";
    }

    /**
     * Обновляет параметры предмета и связанные списки пользователей.
     *
     * @param dto    DTO с обновленными параметрами.
     * @param result результаты валидации DTO.
     * @param model  модель для обработки ошибок.
     * @param auth   объект текущей аутентификации.
     * @return редирект на список предметов.
     */
    @PostMapping("/subject/edit")
    public String editSubject(@Valid @ModelAttribute("editSubjectDto") EditSubjectDto dto,
                              BindingResult result,
                              Model model,
                              Authentication auth) {
        log.info("Admin [{}] initiated update for subject ID: {}", auth.getName(), dto.getId());

        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to update subject ID: {} due to validation errors", auth.getName(), dto.getId());
            model.addAttribute("availableTeachers", userService.getUsersByRole(Role.ROLE_TEACHER));
            model.addAttribute("availableGroups", groupService.getAllGroups());
            return "admin/subject/edit";
        }

        subjectService.updateSubject(dto);
        log.info("Admin [{}] successfully updated subject ID: {}", auth.getName(), dto.getId());
        return "redirect:/admin/subjects";
    }

    /**
     * Изменяет статус доступности предмета с проверкой контента.
     *
     * @param subjectId идентификатор целевого предмета.
     * @param newStatus новый статус (PUBLISHED или HIDDEN).
     * @param ra        атрибуты для передачи флэш-сообщений об ошибках.
     * @param auth      объект аутентификации для логирования.
     * @return редирект на список предметов.
     */
    @PostMapping("/subject/change-status")
    public String changeSubjectStatus(@RequestParam("subjectId") Long subjectId,
                                      @RequestParam("newStatus") ContentStatus newStatus,
                                      RedirectAttributes ra,
                                      Authentication auth) {
        log.info("Admin [{}] initiated status change for subject ID: {} to {}", auth.getName(), subjectId, newStatus);

        if (newStatus == ContentStatus.PUBLISHED) {
            List<String> errors = subjectService.validateSubjectForPublishing(subjectId);
            if (!errors.isEmpty()) {
                log.warn("Admin [{}] failed to publish subject ID: {}. Reason: insufficient content", auth.getName(), subjectId);
                ra.addFlashAttribute("subjectStatusError", "Ошибка: " + String.join(", ", errors));
                return "redirect:/admin/subjects";
            }
        }

        subjectService.changeSubjectStatus(subjectId, newStatus);
        log.info("Admin [{}] successfully changed status for subject ID: {} to {}", auth.getName(), subjectId, newStatus);
        return "redirect:/admin/subjects";
    }

    /**
     * Выполняет пакетное обновление списка групп, допущенных к прохождению предмета.
     *
     * @param subjectId идентификатор целевого предмета.
     * @param groupIds  список ID групп.
     * @param auth      объект аутентификации.
     * @return редирект на список предметов.
     */
    @PostMapping("/subject/update-groups")
    public String updateSubjectGroups(@RequestParam("subjectId") Long subjectId,
                                      @RequestParam(value = "groupIds", required = false) List<Long> groupIds,
                                      Authentication auth) {
        log.info("Admin [{}] initiated bulk group update for subject ID: {}", auth.getName(), subjectId);
        subjectService.updateSubjectGroups(subjectId, groupIds);
        log.info("Admin [{}] successfully updated groups for subject ID: {}", auth.getName(), subjectId);
        return "redirect:/admin/subjects";
    }

    /**
     * Выполняет пакетное обновление списка преподавателей предмета.
     *
     * @param subjectId  идентификатор целевого предмета.
     * @param teacherIds список ID преподавателей (UUID).
     * @param auth       объект аутентификации.
     * @return редирект на список предметов.
     */
    @PostMapping("/subject/update-teachers")
    public String updateSubjectTeachers(@RequestParam("subjectId") Long subjectId,
                                        @RequestParam(value = "teacherIds", required = false) List<String> teacherIds,
                                        Authentication auth) {
        log.info("Admin [{}] initiated bulk teacher update for subject ID: {}", auth.getName(), subjectId);
        subjectService.updateSubjectTeachers(subjectId, teacherIds);
        log.info("Admin [{}] successfully updated teachers for subject ID: {}", auth.getName(), subjectId);
        return "redirect:/admin/subjects";
    }

    /**
     * Изменяет тип учебной дисциплины.
     *
     * @param subjectId идентификатор предмета.
     * @param newType   новый тип предмета.
     * @return редирект на список предметов.
     */
    @PostMapping("/subject/change-type")
    public String changeSubjectType(@RequestParam Long subjectId, @RequestParam SubjectType newType) {
        log.info("Admin initiated subject type change for ID: {} to {}", subjectId, newType);
        subjectService.changeSubjectType(subjectId, newType);
        return "redirect:/admin/subjects";
    }

    /**
     * Изменяет форму контроля учебного предмета.
     *
     * @param subjectId идентификатор предмета.
     * @param newType   новая форма контроля.
     * @param ra        атрибуты для передачи текста ошибки.
     * @return редирект на список предметов.
     */
    @PostMapping("/subject/change-assessment")
    public String changeAssessmentType(@RequestParam Long subjectId, @RequestParam AssessmentType newType, RedirectAttributes ra) {
        log.info("Admin initiated assessment type change for subject ID: {} to {}", subjectId, newType);
        try {
            subjectService.changeAssessmentType(subjectId, newType);
        } catch (IllegalArgumentException ex) {
            log.warn("Assessment change rejected by service: {}", ex.getMessage());
            ra.addFlashAttribute("subjectStatusError", ex.getMessage());
        }
        return "redirect:/admin/subjects";
    }

    /**
     * Удаляет учебный предмет из системы.
     *
     * @param id   идентификатор предмета.
     * @param ra   атрибуты для сообщения об ошибке.
     * @param auth объект аутентификации.
     * @return редирект на список предметов.
     */
    @PostMapping("/subject/delete")
    public String deleteSubject(@RequestParam("id") Long id, RedirectAttributes ra, Authentication auth) {
        log.info("Admin [{}] initiated deletion of subject ID: {}", auth.getName(), id);
        try {
            subjectService.deleteSubject(id);
            log.info("Admin [{}] successfully deleted subject ID: {}", auth.getName(), id);
        } catch (Exception e) {
            log.error("Admin [{}] encountered an error deleting subject ID: {}. Error: {}", auth.getName(), id, e.getMessage(), e);
            ra.addFlashAttribute("subjectStatusError", "Ошибка: не удалось удалить предмет. Обычно мешают оценки студентов в ведомости.");
        }
        return "redirect:/admin/subjects";
    }
}
