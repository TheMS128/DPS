package com.project.controllers;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Глобальный перехватчик для всех контроллеров.
 * <p>
 * Автоматически добавляет системные переменные во все модели Thymeleaf
 * перед их рендерингом.
 *
 * @author Anonymous
 * @version 1.0
 */
@ControllerAdvice
public class GlobalControllerAdvice {

    /**
     * Предоставляет доступ к URI текущего запроса в любом HTML-шаблоне.
     * <p>
     * Решает проблему недоступности объекта #httpServletRequest в Thymeleaf версий 3.1+.
     *
     * @param request текущий HTTP-запрос.
     * @return строка с URI запроса.
     */
    @ModelAttribute("requestURI")
    public String getRequestURI(HttpServletRequest request) {
        return request.getRequestURI();
    }
}
