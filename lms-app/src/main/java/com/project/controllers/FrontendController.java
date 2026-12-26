package com.project.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Страницы, перенесённые на React. Адреса прежние, поэтому старые ссылки работают.
 * <p>
 * Перенёс страницу — добавь её адрес сюда и в {@code frontend/src/App.tsx}.
 */
@Controller
public class FrontendController {

    @GetMapping("/subjects")
    public String index() {
        return "forward:/app/index.html";
    }
}
