package com.project.review;

import java.util.List;

/**
 * Задание на черновик проверки. Имени студента здесь нет: сервису оно не нужно.
 *
 * @param title        название лабораторной
 * @param description  текст задания; может быть пустым
 * @param requirements что проверять
 * @param files        файлы решения
 */
public record ReviewTask(String title, String description, List<Requirement> requirements, List<TaskFile> files) {

    /**
     * Требование к работе.
     *
     * @param id     обозначение внутри задания: R1, R2…
     * @param weight важность от 1 до 3
     */
    public record Requirement(String id, String text, int weight) {
    }

    /**
     * Файл решения.
     *
     * @param key  ключ в хранилище файлов
     * @param name имя, которое дал студент
     */
    public record TaskFile(String key, String name) {
    }
}
