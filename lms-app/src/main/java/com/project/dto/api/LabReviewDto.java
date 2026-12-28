package com.project.dto.api;

import com.project.models.LabRequirement;

import java.util.List;

/**
 * Страница проверки лабораторной: требования и решения студентов.
 */
public record LabReviewDto(Long id,
        Long subjectId,
        String subjectTitle,
        String title,
        int maxScore,
        List<LabRequirement> requirements,
        List<LabSubmissionDto> submissions) {
}
