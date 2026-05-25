package com.project.controllers;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Главный контроллер приложения (Home).
 * <p>
 * Обрабатывает запросы к корневому URL системы LMS. Сюда происходит
 * автоматическое перенаправление после успешной авторизации.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
public class HomeController {

    /**
     * Обрабатывает GET-запрос к корню приложения.
     * <p>
     * Маршрутизирует запрос на представление главной страницы (дашборда).
     *
     * @param auth объект аутентификации текущего пользователя.
     * @return имя представления главной страницы "home/index".
     */
    @GetMapping("/")
    public String index(Authentication auth) {
        String username = (auth != null) ? auth.getName() : "anonymous";
        log.info("User [{}] requested home index view", username);

        return "home/index";
    }
}
