package com.project.dto.api;

/**
 * Учебная группа в списке администратора.
 */
public record GroupCardDto(Long id, String name, int studentCount) {
}
