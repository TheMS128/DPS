package com.project.controllers;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.io.IOException;
import java.util.NoSuchElementException;

/**
 * Глобальный перехватчик для всех контроллеров.
 * <p>
 * Автоматически добавляет системные переменные во все модели Thymeleaf
 * перед их рендерингом.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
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

    /**
     * Отвечает кодом 404, если запрошенной записи нет в базе.
     *
     * @param exception исключение из {@code orElseThrow()}.
     * @param response  ответ, в который записывается код.
     * @throws IOException если ответ отправить не удалось.
     */
    @ExceptionHandler(NoSuchElementException.class)
    public void handleMissingRecord(NoSuchElementException exception, HttpServletResponse response) throws IOException {
        log.warn("Requested record not found", exception);
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }
}
