package com.project.controllers.admin;

import com.project.dto.admin.teacher.CreateTeacherDto;
import com.project.dto.admin.teacher.EditTeacherDto;
import com.project.models.enums.Role;
import com.project.services.admin.AdminSubjectService;
import com.project.services.admin.AdminTeacherService;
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
 * Веб-контроллер для управления профилями преподавателей.
 * <p>
 * Инкапсулирует обработку HTTP запросов для назначения предметов
 * и администрирования лекторов системы.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminTeacherController {

    private final AdminTeacherService teacherService;
    private final AdminUserService userService;
    private final AdminSubjectService subjectService;

    /**
     * Отображает список преподавателей с возможностью фильтрации.
     *
     * @param searchString строка поиска (опционально).
     * @param model        модель для передачи списков.
     * @return имя представления со списком преподавателей "admin/teacher/manage".
     */
    @GetMapping("/teacher/manage")
    public String manageTeachers(@RequestParam(value = "searchString", required = false) String searchString, Model model) {
        log.info("Requested teachers management view. Search filter applied: '{}'", searchString);
        model.addAttribute("teachers", userService.searchUsersByRole(Role.ROLE_TEACHER, searchString));
        model.addAttribute("allSubjects", subjectService.getAllSubjects());
        model.addAttribute("searchString", searchString);
        return "admin/teacher/manage";
    }

    /**
     * Отображает форму для добавления нового преподавателя.
     *
     * @param model модель для передачи пустого DTO.
     * @return имя представления с формой создания преподавателя.
     */
    @GetMapping("/teacher/create")
    public String createTeacher(Model model) {
        log.info("Requested teacher creation form view");
        model.addAttribute("createTeacherDto", new CreateTeacherDto());
        model.addAttribute("subjectsList", subjectService.getAllSubjects());
        return "admin/teacher/create";
    }

    /**
     * Создает новую учетную запись преподавателя и связывает его с выбранными предметами.
     *
     * @param dto    DTO с регистрационными данными.
     * @param result результаты валидации DTO.
     * @param model  модель для возврата данных при ошибке.
     * @param auth   объект аутентификации.
     * @return редирект на список преподавателей.
     */
    @PostMapping("/teacher/create")
    public String createTeacher(@Valid @ModelAttribute("createTeacherDto") CreateTeacherDto dto,
                                BindingResult result,
                                Model model,
                                Authentication auth) {
        log.info("Admin [{}] initiated teacher creation with email: {}", auth.getName(), dto.getEmail());

        if (userService.isEmailTaken(dto.getEmail())) {
            log.warn("Admin [{}] failed to create teacher: Email '{}' is already taken", auth.getName(), dto.getEmail());
            result.rejectValue("email", "error.user", "Email уже используется");
        }
        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to create teacher due to validation errors", auth.getName());
            model.addAttribute("subjectsList", subjectService.getAllSubjects());
            return "admin/teacher/create";
        }

        teacherService.createTeacher(dto);
        log.info("Admin [{}] successfully created teacher with email: {}", auth.getName(), dto.getEmail());
        return "redirect:/admin/teacher/manage";
    }

    /**
     * Отображает форму редактирования профиля преподавателя.
     *
     * @param id    UUID преподавателя.
     * @param model модель для передачи заполненного DTO.
     * @return имя представления формы редактирования.
     */
    @GetMapping("/teacher/edit")
    public String editTeacher(@RequestParam("id") String id, Model model) {
        log.info("Requested teacher edit form view for teacher ID: {}", id);
        model.addAttribute("editTeacherDto", teacherService.getTeacherEditDto(id));
        model.addAttribute("subjectsList", subjectService.getAllSubjects());
        return "admin/teacher/edit";
    }

    /**
     * Обновляет профиль преподавателя и список его дисциплин.
     *
     * @param dto    измененный DTO преподавателя.
     * @param result результаты валидации.
     * @param model  модель данных (используется при ошибке).
     * @param auth   объект текущей аутентификации.
     * @return редирект на страницу управления преподавателями.
     */
    @PostMapping("/teacher/edit")
    public String editTeacher(@Valid @ModelAttribute("editTeacherDto") EditTeacherDto dto,
                              BindingResult result,
                              Model model,
                              Authentication auth) {
        log.info("Admin [{}] initiated update for teacher ID: {}", auth.getName(), dto.getId());

        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to update teacher ID: {} due to validation errors", auth.getName(), dto.getId());
            model.addAttribute("subjectsList", subjectService.getAllSubjects());
            return "admin/teacher/edit";
        }

        teacherService.updateTeacher(dto);
        log.info("Admin [{}] successfully updated teacher ID: {}", auth.getName(), dto.getId());
        return "redirect:/admin/teacher/manage";
    }

    /**
     * Быстрое пакетное назначение или отвязка предметов от преподавателя.
     *
     * @param teacherId  UUID преподавателя.
     * @param subjectIds список ID предметов (может быть пустым).
     * @param auth       объект аутентификации.
     * @return редирект на список преподавателей.
     */
    @PostMapping("/teacher/update-subjects")
    public String updateTeacherSubjects(@RequestParam("teacherId") String teacherId,
                                        @RequestParam(value = "subjectIds", required = false) List<Long> subjectIds,
                                        Authentication auth) {
        log.info("Admin [{}] initiated bulk subject update for teacher ID: {}", auth.getName(), teacherId);
        teacherService.updateTeacherSubjects(teacherId, subjectIds);
        log.info("Admin [{}] successfully updated subjects for teacher ID: {}", auth.getName(), teacherId);
        return "redirect:/admin/teacher/manage";
    }

    /**
     * Удаляет учетную запись преподавателя из системы.
     *
     * @param id   идентификатор преподавателя (UUID).
     * @param ra   атрибуты для сообщения об ошибке.
     * @param auth объект аутентификации.
     * @return редирект на список преподавателей.
     */
    @PostMapping("/teacher/delete")
    public String deleteTeacher(@RequestParam("id") String id, RedirectAttributes ra, Authentication auth) {
        log.info("Admin [{}] initiated deletion of teacher ID: {}", auth.getName(), id);
        try {
            teacherService.deleteTeacher(id);
            log.info("Admin [{}] successfully deleted teacher ID: {}", auth.getName(), id);
        } catch (Exception e) {
            log.error("Admin [{}] encountered an error deleting teacher ID: {}. Error: {}", auth.getName(), id, e.getMessage(), e);
            ra.addFlashAttribute("errorMessage", "Не удалось удалить преподавателя: обычно мешают утверждённые им оценки или свои работы. "
                    + "Чтобы закрыть вход в систему, смените пароль учётной записи.");
        }
        return "redirect:/admin/teacher/manage";
    }
}
