package com.project.dto.api;

import java.util.List;

/**
 * Лекция в форме преподавателя.
 */
public record LectureEditDto(Long id, Long subjectId, Long sectionId, String title, boolean published, List<FileDto> files) {
}
