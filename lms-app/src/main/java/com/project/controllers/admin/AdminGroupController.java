package com.project.controllers.admin;

import com.project.dto.admin.group.CreateGroupDto;
import com.project.dto.admin.group.EditGroupDto;
import com.project.models.enums.Role;
import com.project.services.admin.AdminGroupService;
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
 * Веб-контроллер для управления академическими группами.
 * <p>
 * Обрабатывает маршрутизацию для создания, редактирования и массового
 * добавления студентов в учебные группы.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminGroupController {

    private final AdminGroupService groupService;
    private final AdminUserService userService;

    /**
     * Отображает список всех учебных групп с возможностью поиска.
     *
     * @param searchString строка для фильтрации списка групп (опционально).
     * @param model        объект для передачи найденных данных в представление.
     * @return имя представления со списком групп "admin/group/manage".
     */
    @GetMapping("/groups")
    public String manageGroups(@RequestParam(value = "searchString", required = false) String searchString, Model model) {
        log.info("Requested groups management view. Search filter applied: '{}'", searchString);
        model.addAttribute("groupsList", groupService.searchGroups(searchString));
        model.addAttribute("studentsList", userService.getUsersByRole(Role.ROLE_STUDENT));
        return "admin/group/manage";
    }

    /**
     * Отображает форму для создания новой учебной группы.
     *
     * @param model объект для передачи пустого DTO в представление.
     * @return имя представления с формой создания "admin/group/create".
     */
    @GetMapping("/group/create")
    public String createGroup(Model model) {
        log.info("Requested group creation form view");
        model.addAttribute("createGroupDto", new CreateGroupDto());
        model.addAttribute("availableStudents", groupService.getStudentsWithoutGroup());
        return "admin/group/create";
    }

    /**
     * Обрабатывает POST-запрос на создание новой учебной группы.
     *
     * @param dto    DTO с параметрами новой группы.
     * @param result результаты валидации DTO.
     * @param model  модель для возврата списков при ошибках.
     * @param auth   объект аутентификации администратора.
     * @return редирект на список групп или возврат формы при ошибках.
     */
    @PostMapping("/group/create")
    public String createGroup(@Valid @ModelAttribute("createGroupDto") CreateGroupDto dto,
                              BindingResult result,
                              Model model,
                              Authentication auth) {
        log.info("Admin [{}] initiated group creation with name: '{}'", auth.getName(), dto.getGroupName());

        if (groupService.isGroupNameTaken(dto.getGroupName())) {
            log.warn("Admin [{}] failed to create group: Name '{}' is already taken", auth.getName(), dto.getGroupName());
            result.rejectValue("groupName", "error.group", "Группа с таким названием уже существует");
        }
        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to create group due to validation errors", auth.getName());
            model.addAttribute("availableStudents", groupService.getStudentsWithoutGroup());
            return "admin/group/create";
        }

        groupService.createGroup(dto);
        log.info("Admin [{}] successfully created group: '{}'", auth.getName(), dto.getGroupName());
        return "redirect:/admin/groups";
    }

    /**
     * Отображает форму редактирования существующей учебной группы.
     *
     * @param id    идентификатор редактируемой группы.
     * @param model модель для передачи предзаполненного DTO.
     * @return имя представления формы редактирования "admin/group/edit".
     */
    @GetMapping("/group/edit")
    public String editGroup(@RequestParam("id") Long id, Model model) {
        log.info("Requested group edit form view for group ID: {}", id);
        model.addAttribute("editGroupDto", groupService.getGroupEditDto(id));
        model.addAttribute("availableForThisGroup", groupService.getStudentsForGroupEditing(id));
        model.addAttribute("allStudentsInSystem", userService.getUsersByRole(Role.ROLE_STUDENT));
        return "admin/group/edit";
    }

    /**
     * Обрабатывает POST-запрос на обновление параметров группы.
     *
     * @param dto    DTO с новыми данными группы.
     * @param result результаты валидации формы.
     * @param model  модель для возврата данных при ошибке.
     * @param auth   объект текущей аутентификации.
     * @return редирект на список групп или возврат формы при ошибке.
     */
    @PostMapping("/group/edit")
    public String editGroup(@Valid @ModelAttribute("editGroupDto") EditGroupDto dto,
                            BindingResult result,
                            Model model,
                            Authentication auth) {
        log.info("Admin [{}] initiated update for group ID: {}", auth.getName(), dto.getId());

        if (result.hasErrors()) {
            log.warn("Admin [{}] failed to update group ID: {} due to validation errors", auth.getName(), dto.getId());
            model.addAttribute("availableForThisGroup", groupService.getStudentsForGroupEditing(dto.getId()));
            model.addAttribute("allStudentsInSystem", userService.getUsersByRole(Role.ROLE_STUDENT));
            return "admin/group/edit";
        }

        groupService.updateGroup(dto);
        log.info("Admin [{}] successfully updated group ID: {}", auth.getName(), dto.getId());
        return "redirect:/admin/groups";
    }

    /**
     * Выполняет пакетное обновление состава студентов в указанной группе.
     *
     * @param groupId    идентификатор обновляемой группы.
     * @param studentIds список UUID студентов для привязки.
     * @param auth       объект аутентификации.
     * @return редирект на страницу управления группами.
     */
    @PostMapping("/group/update-students")
    public String updateGroupStudents(@RequestParam("groupId") Long groupId,
                                      @RequestParam(value = "studentIds", required = false) List<String> studentIds,
                                      Authentication auth) {
        log.info("Admin [{}] initiated bulk student update for group ID: {}", auth.getName(), groupId);
        groupService.updateGroupStudents(groupId, studentIds);
        log.info("Admin [{}] successfully updated students for group ID: {}", auth.getName(), groupId);
        return "redirect:/admin/groups";
    }

    /**
     * Удаляет учебную группу из системы.
     *
     * @param id   идентификатор группы.
     * @param ra   атрибуты для сообщения об ошибке.
     * @param auth объект аутентификации администратора.
     * @return редирект на список групп.
     */
    @PostMapping("/group/delete")
    public String deleteGroup(@RequestParam("id") Long id, RedirectAttributes ra, Authentication auth) {
        log.info("Admin [{}] initiated deletion of group ID: {}", auth.getName(), id);
        try {
            groupService.deleteGroup(id);
            log.info("Admin [{}] successfully deleted group ID: {}", auth.getName(), id);
        } catch (Exception e) {
            log.error("Admin [{}] encountered an error deleting group ID: {}. Error: {}", auth.getName(), id, e.getMessage(), e);
            ra.addFlashAttribute("errorMessage", "Не удалось удалить группу.");
        }
        return "redirect:/admin/groups";
    }
}
