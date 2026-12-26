package com.project.controllers.admin;

import com.project.dto.admin.student.CreateStudentDto;
import com.project.dto.admin.student.EditStudentDto;
import com.project.models.enums.Role;
import com.project.services.admin.AdminGroupService;
import com.project.services.admin.AdminStudentService;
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

/**
 * Веб-контроллер для управления студентами.
 * <p>
 * Обеспечивает навигацию и обработку форм для создания, редактирования,
 * удаления учетных записей студентов и привязки их к группам.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminStudentController {

    private final AdminStudentService studentService;
    private final AdminGroupService groupService;
    private final AdminUserService userService;

    /**
     * Отображает список всех студентов в системе с возможностью текстовой фильтрации.
     *
     * @param searchString строка поиска для фильтрации студентов (опционально).
     * @param model        объект для передачи данных в представление.
     * @return имя представления со списком студентов "admin/student/manage".
     */
    @GetMapping("/students")
    public String manageStudents(@RequestParam(value = "searchString", required = false) String searchString, Model model) {
        log.info("Requested students management view. Search filter applied: '{}'", searchString);
        model.addAttribute("students", userService.searchUsersByRole(Role.ROLE_STUDENT, searchString));
        model.addAttribute("allGroups", groupService.getAllGroups());
        model.addAttribute("searchString", searchString);
        return "admin/student/manage";
    }

    /**
     * Отображает форму для создания новой учетной записи студента.
     *
     * @param model объект для передачи данных формы в представление.
     * @return имя представления с формой создания студента "admin/student/create".
     */
    @GetMapping("/student/create")
    public String createStudent(Model model) {
        log.info("Requested student creation form view");
        model.addAttribute("createStudentDto", new CreateStudentDto());
        model.addAttribute("groupsList", groupService.getAllGroups());
        return "admin/student/create";
    }

    /**
     * Обрабатывает POST-запрос на создание нового студента.
     *
     * @param dto    передаваемый DTO с данными нового студента.
     * @param result объект BindingResult для хранения результатов валидации.
     * @param model  объект для возврата списков в форму при возникновении ошибок.
     * @param auth   объект текущей аутентификации.
     * @return редирект на список студентов или возврат формы при ошибках.
     */
    @PostMapping("/student/create")
    public String createStudent(@Valid @ModelAttribute("createStudentDto") CreateStudentDto dto,
                                BindingResult result,
                                Model model,
                                Authentication auth) {
        log.info("Admin [{}] initiated student creation with email: {}", auth.getName(), dto.getEmail());

        if (userService.isEmailTaken(dto.getEmail())) {
            log.warn("Admin [{}] failed to create student: Email '{}' is already taken", auth.getName(), dto.getEmail());
            result.rejectValue("email", "error.user", "Email уже занят");
        }
        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to create student due to validation errors", auth.getName());
            model.addAttribute("groupsList", groupService.getAllGroups());
            return "admin/student/create";
        }

        studentService.createStudent(dto);
        log.info("Admin [{}] successfully created student with email: {}", auth.getName(), dto.getEmail());
        return "redirect:/admin/students";
    }

    /**
     * Отображает форму для редактирования данных существующего студента.
     *
     * @param id    уникальный идентификатор (UUID) студента.
     * @param model объект для передачи заполненного DTO в представление.
     * @return имя представления с формой редактирования профиля "admin/student/edit".
     */
    @GetMapping("/student/edit")
    public String editStudent(@RequestParam("id") String id, Model model) {
        log.info("Requested student edit form view for student ID: {}", id);
        model.addAttribute("editStudentDto", studentService.getStudentEditDto(id));
        model.addAttribute("groupsList", groupService.getAllGroups());
        return "admin/student/edit";
    }

    /**
     * Обрабатывает POST-запрос на обновление данных профиля студента.
     *
     * @param dto    DTO с измененными данными профиля.
     * @param result объект для хранения результатов валидации DTO.
     * @param model  объект для возврата необходимых списков при ошибке валидации.
     * @param auth   объект текущей аутентификации.
     * @return редирект на страницу списка студентов или возврат формы при ошибках.
     */
    @PostMapping("/student/edit")
    public String editStudent(@Valid @ModelAttribute("editStudentDto") EditStudentDto dto,
                              BindingResult result,
                              Model model,
                              Authentication auth) {
        log.info("Admin [{}] initiated update for student ID: {}", auth.getName(), dto.getId());

        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to update student ID: {} due to validation errors", auth.getName(), dto.getId());
            model.addAttribute("groupsList", groupService.getAllGroups());
            return "admin/student/edit";
        }

        studentService.updateStudent(dto);
        log.info("Admin [{}] successfully updated student ID: {}", auth.getName(), dto.getId());
        return "redirect:/admin/students";
    }

    /**
     * Выполняет быстрое обновление привязки студента к учебной группе.
     *
     * @param studentId       уникальный идентификатор студента (UUID).
     * @param selectedGroupId идентификатор выбранной группы (может быть null, если группу нужно убрать).
     * @return редирект на список студентов.
     */
    @PostMapping("/student/update-group")
    public String updateStudentGroup(@RequestParam("studentId") String studentId,
                                     @RequestParam(value = "selectedGroupId", required = false) Long selectedGroupId) {
        log.info("Initiated quick group update for student ID: {}, new group ID: {}", studentId, selectedGroupId);
        studentService.updateStudentGroup(studentId, selectedGroupId);
        log.info("Successfully updated group for student ID: {}", studentId);
        return "redirect:/admin/students";
    }

    /**
     * Удаляет учетную запись студента из системы.
     *
     * @param id   уникальный идентификатор студента (UUID).
     * @param ra   атрибуты для сообщения об ошибке.
     * @param auth объект текущей аутентификации.
     * @return редирект на список студентов.
     */
    @PostMapping("/student/delete")
    public String deleteStudent(@RequestParam("id") String id, RedirectAttributes ra, Authentication auth) {
        log.info("Admin [{}] initiated deletion of student ID: {}", auth.getName(), id);
        try {
            userService.deleteUser(id);
            log.info("Admin [{}] successfully deleted student ID: {}", auth.getName(), id);
        } catch (Exception e) {
            log.error("Admin [{}] encountered an error deleting student ID: {}. Error: {}", auth.getName(), id, e.getMessage(), e);
            ra.addFlashAttribute("errorMessage", "Не удалось удалить студента: мешают сданные работы, пройденные тесты или оценки. "
                    + "Чтобы закрыть вход в систему, заблокируйте учётную запись.");
        }
        return "redirect:/admin/students";
    }
}
