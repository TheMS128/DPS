package com.project.services.coursecontent;

import org.jspecify.annotations.Nullable;

/**
 * Общее правило для названий разделов и материалов курса.
 */
public final class MaterialTitle {

    private static final int MAX_LENGTH = 255;

    private MaterialTitle() {
    }

    /**
     * Убирает пробелы по краям и проверяет длину.
     *
     * @param owner чьё это название, в родительном падеже: «лекции», «теста»
     * @throws IllegalArgumentException если название не подходит; сообщение можно показать пользователю
     */
    public static String check(@Nullable String title, String owner) {
        String result = title == null ? "" : title.strip();
        if (result.isEmpty()) {
            throw new IllegalArgumentException("Введите название " + owner + ".");
        }
        if (result.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Название " + owner + " должно быть не длиннее " + MAX_LENGTH + " символов.");
        }
        return result;
    }
}
