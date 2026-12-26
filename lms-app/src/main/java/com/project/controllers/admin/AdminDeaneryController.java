package com.project.controllers.admin;

import com.project.dto.admin.deanery.CreateDeaneryDto;
import com.project.dto.admin.deanery.EditDeaneryDto;
import com.project.models.enums.Role;
import com.project.services.admin.AdminDeaneryService;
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
 * Веб-контроллер управления сотрудниками деканата.
 * <p>
 * Обрабатывает HTTP-запросы для просмотра, создания и редактирования
 * профилей сотрудников учебной части.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminDeaneryController {

    private final AdminDeaneryService deaneryService;
    private final AdminUserService userService;

    /**
     * Отображает список сотрудников деканата с возможностью фильтрации.
     *
     * @param searchString строка поиска (опционально).
     * @param model        модель для передачи списка сотрудников.
     * @return имя представления со списком "admin/deanery/manage".
     */
    @GetMapping("/deanery/manage")
    public String manageDeanery(@RequestParam(value = "searchString", required = false) String searchString, Model model) {
        log.info("Requested deanery staff management view. Search filter applied: '{}'", searchString);
        model.addAttribute("deaneryStaff", userService.searchUsersByRole(Role.ROLE_DEANERY, searchString));
        model.addAttribute("searchString", searchString);
        return "admin/deanery/manage";
    }

    /**
     * Отображает форму для создания нового сотрудника деканата.
     *
     * @param model модель для передачи пустого DTO.
     * @return имя представления с формой "admin/deanery/create".
     */
    @GetMapping("/deanery/create")
    public String createDeanery(Model model) {
        log.info("Requested deanery staff creation form view");
        model.addAttribute("createDeaneryDto", new CreateDeaneryDto());
        return "admin/deanery/create";
    }

    /**
     * Создает новую учетную запись сотрудника деканата.
     *
     * @param dto    DTO с регистрационными данными.
     * @param result результаты валидации DTO.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на список сотрудников деканата.
     */
    @PostMapping("/deanery/create")
    public String createDeanery(@Valid @ModelAttribute("createDeaneryDto") CreateDeaneryDto dto,
                                BindingResult result,
                                Authentication auth) {
        log.info("Admin [{}] initiated deanery staff creation with email: {}", auth.getName(), dto.getEmail());

        if (userService.isEmailTaken(dto.getEmail())) {
            log.warn("Admin [{}] failed to create deanery staff: Email '{}' is already taken", auth.getName(), dto.getEmail());
            result.rejectValue("email", "error.user", "Email уже используется");
        }
        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to create deanery staff due to validation errors", auth.getName());
            return "admin/deanery/create";
        }

        deaneryService.createDeanery(dto);
        log.info("Admin [{}] successfully created deanery staff with email: {}", auth.getName(), dto.getEmail());
        return "redirect:/admin/deanery/manage";
    }

    /**
     * Отображает форму редактирования профиля сотрудника деканата.
     *
     * @param id    UUID сотрудника.
     * @param model модель для передачи заполненного DTO.
     * @return имя представления формы "admin/deanery/edit".
     */
    @GetMapping("/deanery/edit")
    public String editDeanery(@RequestParam("id") String id, Model model) {
        log.info("Requested deanery staff edit form view for ID: {}", id);
        model.addAttribute("editDeaneryDto", deaneryService.getDeaneryEditDto(id));
        return "admin/deanery/edit";
    }

    /**
     * Обновляет профиль сотрудника деканата.
     *
     * @param dto    измененный DTO.
     * @param result результаты валидации.
     * @param auth   объект текущей аутентификации.
     * @return редирект на страницу управления деканатом.
     */
    @PostMapping("/deanery/edit")
    public String editDeanery(@Valid @ModelAttribute("editDeaneryDto") EditDeaneryDto dto,
                              BindingResult result,
                              Authentication auth) {
        log.info("Admin [{}] initiated update for deanery staff ID: {}", auth.getName(), dto.getId());

        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to update deanery staff ID: {} due to validation errors", auth.getName(), dto.getId());
            return "admin/deanery/edit";
        }

        deaneryService.updateDeanery(dto);
        log.info("Admin [{}] successfully updated deanery staff ID: {}", auth.getName(), dto.getId());
        return "redirect:/admin/deanery/manage";
    }

    /**
     * Удаляет учетную запись сотрудника деканата из системы.
     *
     * @param id   идентификатор пользователя (UUID).
     * @param ra   атрибуты для сообщения об ошибке.
     * @param auth объект аутентификации.
     * @return редирект на список сотрудников деканата.
     */
    @PostMapping("/deanery/delete")
    public String deleteDeanery(@RequestParam("id") String id, RedirectAttributes ra, Authentication auth) {
        log.info("Admin [{}] initiated deletion of deanery staff ID: {}", auth.getName(), id);
        try {
            userService.deleteUser(id);
            log.info("Admin [{}] successfully deleted deanery staff ID: {}", auth.getName(), id);
        } catch (Exception e) {
            log.error("Admin [{}] encountered an error deleting deanery staff ID: {}. Error: {}", auth.getName(), id, e.getMessage(), e);
            ra.addFlashAttribute("errorMessage", "Не удалось удалить сотрудника деканата. "
                    + "Чтобы закрыть вход в систему, смените пароль учётной записи.");
        }
        return "redirect:/admin/deanery/manage";
    }
}
