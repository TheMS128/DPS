package com.project.controllers.admin;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Веб-контроллер стартовой панели администратора.
 * <p>
 * Обеспечивает отображение главной страницы панели управления системой.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardController {

    /**
     * Отображает главную страницу панели администратора.
     * <p>
     * Маршрутизирует администратора на корневой дашборд.
     *
     * @return имя представления главной страницы "admin/index".
     */
    @GetMapping
    public String index() {
        log.info("Requested admin dashboard index view");
        return "admin/index";
    }
}
