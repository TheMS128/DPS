package com.project.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Страницы, перенесённые на React. Адреса прежние, поэтому старые ссылки работают.
 * <p>
 * Перенёс страницу — добавь её адрес сюда и в {@code frontend/src/pages.ts}.
 */
@Controller
public class FrontendController {

    @GetMapping({"/subjects", "/subjects/details/{id:\\d+}", "/subjects/lab",
            "/subjects/start-test", "/subjects/take-test", "/subjects/test-result", "/labs/{id:\\d+}/submissions"})
    public String index() {
        return "forward:/app/index.html";
    }
}
