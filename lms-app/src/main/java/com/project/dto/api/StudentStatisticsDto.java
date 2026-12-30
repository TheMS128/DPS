package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Статистика студента по предмету. Учитываются только видимые ему работы и тесты.
 *
 * @param score         текущая сумма баллов
 * @param requiredScore наибольшая сумма баллов за обязательные работы и тесты
 * @param progress      доля {@code score} от {@code requiredScore} в процентах, не больше 100;
 *                      {@code null}, если обязательных заданий нет
 * @param groupAverage  средняя сумма баллов по группе студента, включая его самого
 * @param labs          сданные лабораторные: решение отправлено, оценка не важна
 * @param tests         пройденные тесты: есть завершённая попытка
 * @param attempts      завершённые попытки по тестам; тесты без попыток не приходят
 */
public record StudentStatisticsDto(Long subjectId,
        String subjectTitle,
        float score,
        float requiredScore,
        @Nullable Integer progress,
        float groupAverage,
        CompletionDto labs,
        CompletionDto tests,
        List<TestScoresDto> attempts) {

    public record CompletionDto(int done, int total) {
    }

    /**
     * Баллы за попытки одного теста.
     *
     * @param maxScore сумма баллов за вопросы теста сейчас; прошлые попытки могли идти по другим вопросам
     * @param scores   попытки, начиная с первой
     */
    public record TestScoresDto(Long testId, String title, int maxScore, List<ScoreDto> scores) {
    }

    public record ScoreDto(Instant finishedAt, float score) {
    }
}
