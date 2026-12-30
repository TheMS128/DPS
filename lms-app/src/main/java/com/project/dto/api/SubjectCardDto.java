package com.project.dto.api;

import com.project.dto.subjects.StudentGradeDto;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.SubjectType;
import org.jspecify.annotations.Nullable;

/**
 * Карточка предмета в списке.
 *
 * @param description  описание, может отсутствовать
 * @param published    опубликован ли предмет; студенту приходят только опубликованные
 * @param lectureCount число лекций; для студента — только видимых ему
 * @param testCount    число тестов; для студента — только видимых ему
 * @param groupCount   число записанных групп; студенту не сообщается
 * @param grade        успеваемость студента; остальным не приходит
 */
public record SubjectCardDto(Long id,
        String title,
        @Nullable String description,
        boolean published,
        SubjectType subjectType,
        AssessmentType assessmentType,
        int lectureCount,
        int testCount,
        @Nullable Integer groupCount,
        @Nullable StudentGradeDto grade) {
}
