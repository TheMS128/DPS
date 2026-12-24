package com.project.dto.subjects;

import java.util.List;

/**
 * Раздел курса с содержимым для страниц студента и преподавателя.
 */
public record CourseSectionDto(Long id, String title, boolean hidden, List<CourseItemDto> items) {
}
