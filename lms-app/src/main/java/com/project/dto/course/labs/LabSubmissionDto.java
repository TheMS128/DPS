package com.project.dto.course.labs;

import com.project.dto.api.LabVersionDto;

import java.util.List;

/**
 * Решение студента для страницы проверки.
 *
 * @param versions версии, начиная с последней; хотя бы одна есть всегда
 */
public record LabSubmissionDto(String studentName, String groupName, List<LabVersionDto> versions) {

    public LabVersionDto latest() {
        return versions.getFirst();
    }

    public List<LabVersionDto> previous() {
        return versions.subList(1, versions.size());
    }

    /**
     * Последняя версия не проверена, хотя одна из прежних уже оценена.
     */
    public boolean changedAfterGrading() {
        return latest().score() == null && previous().stream().anyMatch(version -> version.score() != null);
    }
}
