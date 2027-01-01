package com.project.dto.api;

import com.project.models.enums.Role;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Учётная запись в списке администратора.
 *
 * @param groupId  учебная группа, есть только у студента
 * @param subjects предметы преподавателя по названию; у остальных список пуст
 */
public record AccountDto(String id,
        Role role,
        String fullName,
        String email,
        @Nullable String description,
        boolean blocked,
        @Nullable Long groupId,
        @Nullable String groupName,
        List<AccountSubjectDto> subjects) {

    public record AccountSubjectDto(Long id, String title) {
    }
}
