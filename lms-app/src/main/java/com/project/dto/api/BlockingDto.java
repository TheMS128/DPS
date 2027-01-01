package com.project.dto.api;

/**
 * Закрыть пользователю вход или открыть снова.
 */
public record BlockingDto(boolean blocked) {
}
