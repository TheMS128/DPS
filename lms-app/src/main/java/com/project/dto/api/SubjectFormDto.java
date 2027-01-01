package com.project.dto.api;

import com.project.models.enums.AssessmentType;
import com.project.models.enums.SubjectType;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Предмет в форме администратора. Публикация меняется отдельно.
 *
 * @param teacherIds полный список преподавателей: не указанные теряют доступ
 * @param groupIds   полный список групп: не указанные теряют доступ
 */
public record SubjectFormDto(@Nullable String title,
        @Nullable String description,
        SubjectType subjectType,
        AssessmentType assessmentType,
        List<String> teacherIds,
        List<Long> groupIds) {
}
