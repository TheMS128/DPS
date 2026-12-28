package com.project.aireview.content;

import java.util.List;

/**
 * Текст работы, готовый для модели.
 *
 * @param text        содержимое файлов подряд, у каждого заголовок с именем
 * @param unreadFiles имена файлов, текст которых прочитать не удалось
 * @param warnings    что подозрительного убрано из текста
 */
public record Work(String text, List<String> unreadFiles, List<String> warnings) {
}
