package com.project.repositories.projections;

/**
 * Балл студента за лабораторную или тест.
 */
public record ItemScore(String studentId, Long itemId, Float score) {
}
