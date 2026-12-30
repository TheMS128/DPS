package com.project.models;

/**
 * Требование к лабораторной, которое проверяет черновик.
 *
 * @param weight важность от 1 до 3
 */
public record LabRequirement(String text, int weight) {
}
