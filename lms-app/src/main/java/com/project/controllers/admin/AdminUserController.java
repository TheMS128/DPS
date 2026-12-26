package com.project.controllers.admin;

import com.project.models.User;
import com.project.services.admin.AdminUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Действия администратора, одинаковые для студентов, преподавателей и сотрудников деканата.
 */
@Slf4j
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService userService;

    /**
     * Закрывает или снова открывает пользователю вход.
     *
     * @param id      идентификатор пользователя.
     * @param blocked закрыть вход или открыть.
     * @param auth    текущий администратор.
     * @return редирект на список, в котором находится пользователь.
     */
    @PostMapping("/user/block")
    public String setBlocked(@RequestParam String id, @RequestParam boolean blocked, Authentication auth) {
        log.info("Admin [{}] sets blocked={} for user ID: {}", auth.getName(), blocked, id);
        User user = userService.setBlocked(id, blocked);
        return switch (user.getRole()) {
            case ROLE_STUDENT -> "redirect:/admin/students";
            case ROLE_TEACHER -> "redirect:/admin/teacher/manage";
            case ROLE_DEANERY -> "redirect:/admin/deanery/manage";
            case ROLE_ADMIN -> "redirect:/admin";
        };
    }
}
