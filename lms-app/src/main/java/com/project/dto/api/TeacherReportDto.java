package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Кого включить в отчёт об активности. Без списка — всех преподавателей.
 */
public record TeacherReportDto(@Nullable List<String> teacherIds) {
}
