package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Кого включить в отчёт об успеваемости: группу или выбранных студентов. Без того и другого — всех.
 */
public record StudentReportDto(@Nullable Long groupId, @Nullable List<String> studentIds) {
}
