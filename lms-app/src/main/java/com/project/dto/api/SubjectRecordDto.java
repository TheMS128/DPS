package com.project.dto.api;

import com.project.models.enums.AssessmentType;
import com.project.models.enums.SubjectType;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Предмет в реестре администратора.
 *
 * @param teachers назначенные преподаватели по ФИО
 * @param groups   назначенные группы по названию
 */
public record SubjectRecordDto(Long id,
        String title,
        @Nullable String description,
        SubjectType subjectType,
        AssessmentType assessmentType,
        boolean published,
        List<AssignedTeacherDto> teachers,
        List<AssignedGroupDto> groups) {

    public record AssignedTeacherDto(String id, String fullName) {
    }

    public record AssignedGroupDto(Long id, String name) {
    }
}
