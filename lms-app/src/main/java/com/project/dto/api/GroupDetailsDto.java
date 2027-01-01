package com.project.dto.api;

import java.util.List;

/**
 * Учебная группа с составом по ФИО.
 */
public record GroupDetailsDto(Long id, String name, List<GroupMemberDto> students) {

    public record GroupMemberDto(String id, String fullName, String email) {
    }
}
