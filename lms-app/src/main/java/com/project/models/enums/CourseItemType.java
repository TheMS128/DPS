package com.project.models.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Вид элемента курса.
 */
@Getter
@RequiredArgsConstructor
public enum CourseItemType {

    /**
     * Лекция.
     */
    LECTURE("Материалы"),

    /**
     * Тест.
     */
    TEST("Тестирование"),

    /**
     * Лабораторная или практическая работа.
     */
    LAB("Практика");

    /**
     * Раздел, в который элемент попадает, если преподаватель не выбрал другой.
     */
    private final String defaultSectionTitle;
}
