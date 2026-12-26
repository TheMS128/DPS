package com.project.controllers;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Инфраструктурный контроллер для управления процессами доступа.
 * <p>
 * Обеспечивает маршрутизацию для системных страниц: авторизации
 * и уведомлений об ограничении прав.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
public class AccountController {

    /**
     * Отображает страницу входа в систему.
     * <p>
     * Если сессия пользователя уже активна, выполняется перенаправление
     * на главную страницу для исключения повторного ввода учетных данных.
     *
     * @param authentication объект аутентификации из Security Context.
     * @return строка перенаправления "redirect:/" или имя шаблона "login".
     */
    @GetMapping("/login")
    public String login(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {

            log.info("Authenticated user [{}] requested login page. Redirecting to home", authentication.getName());
            return "redirect:/";
        }

        log.info("Anonymous user requested login page");
        return "login";
    }

    /**
     * Отображает страницу ошибки 403 (Доступ запрещен).
     * <p>
     * Метод вызывается при попытке доступа к защищенным ресурсам
     * с недостаточными правами. Отказ сохраняет метод исходного запроса, поэтому подходит любой.
     *
     * @param auth объект аутентификации пользователя.
     * @return имя представления ошибки доступа "access-denied".
     */
    @RequestMapping("/access-denied")
    public String accessDenied(Authentication auth) {
        String username = (auth != null) ? auth.getName() : "anonymous";
        log.warn("Access denied handler triggered for user [{}]", username);

        return "access-denied";
    }
}
