package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Статистика предмета для преподавателя.
 *
 * @param students        сколько студентов записано на предмет
 * @param ranges          распределение студентов по текущей сумме баллов, от низких к высоким
 * @param uncheckedLabs   решения опубликованных лабораторных, последняя версия которых ещё без оценки
 * @param failingStudents сколько студентов по текущей сумме баллов получили бы неудовлетворительную оценку
 * @param failingPercent  их доля в процентах; {@code null}, если студентов нет
 */
public record SubjectStatisticsDto(Long subjectId,
        String subjectTitle,
        int students,
        List<ScoreRangeDto> ranges,
        int uncheckedLabs,
        int failingStudents,
        @Nullable Integer failingPercent) {

    /**
     * Дробный балл относится к интервалу, в который он попадает при округлении вверх: 60,5 — это 61–72.
     */
    public record ScoreRangeDto(int from, int to, int students) {
    }
}
