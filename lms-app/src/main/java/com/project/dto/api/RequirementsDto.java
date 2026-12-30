package com.project.dto.api;

import com.project.models.LabRequirement;

import java.util.List;

/**
 * Новый список требований к лабораторной; пустой выключает черновики.
 */
public record RequirementsDto(List<LabRequirement> requirements) {
}
