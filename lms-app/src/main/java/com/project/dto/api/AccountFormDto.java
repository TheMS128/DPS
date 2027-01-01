package com.project.dto.api;

import com.project.models.enums.Role;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Учётная запись в форме администратора.
 *
 * @param role       у существующей записи должна совпадать с её ролью
 * @param password   при изменении можно не передавать: пароль останется прежним
 * @param groupId    группа студента; без неё студент не состоит в группе
 * @param subjectIds полный список предметов преподавателя, для него обязателен
 */
public record AccountFormDto(Role role,
        @Nullable String fullName,
        @Nullable String email,
        @Nullable String password,
        @Nullable String description,
        @Nullable Long groupId,
        @Nullable List<Long> subjectIds) {

    /**
     * Без пароля: запись может попасть в журнал.
     */
    @Override
    public String toString() {
        return "AccountFormDto[role=" + role + ", email=" + email + "]";
    }
}
