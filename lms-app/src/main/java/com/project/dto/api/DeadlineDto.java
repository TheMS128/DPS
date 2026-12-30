package com.project.dto.api;

import java.time.Instant;

/**
 * Невыполненное задание студента с приближающимся сроком.
 *
 * @param id идентификатор теста или лабораторной, смотря что в {@code kind}
 */
public record DeadlineDto(Kind kind,
        Long id,
        String title,
        Long subjectId,
        String subjectTitle,
        boolean mandatory,
        Instant deadline) {

    public enum Kind {

        TEST,
        LAB
    }
}
