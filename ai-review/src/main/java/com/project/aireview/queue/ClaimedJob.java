package com.project.aireview.queue;

import com.project.review.ReviewTask;

import java.time.OffsetDateTime;

/**
 * Взятое задание.
 *
 * @param attempt    номер попытки, начиная с единицы
 * @param leaseUntil до какого времени задание наше; по нему же видно, не взял ли его кто-то другой
 */
public record ClaimedJob(long id, ReviewTask task, int attempt, OffsetDateTime leaseUntil) {
}
