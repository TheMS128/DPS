package com.project.storage;

import java.util.Arrays;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Генерация и проверка ключей. Единственное место, где решается защита от path traversal.
 */
final class StorageKeys {

    private static final Pattern DIRECTORY = Pattern.compile("[a-z0-9-]+(/[a-z0-9-]+)*");

    private StorageKeys() {
    }

    static String newKey(String directory, String originalFileName) {
        if (directory == null || !DIRECTORY.matcher(directory).matches()) {
            throw new IllegalArgumentException("Некорректный раздел хранилища: " + directory);
        }
        return directory + "/" + UUID.randomUUID() + "_" + fileName(originalFileName);
    }

    /**
     * Оставляет от имени только последний сегмент: браузеры и ОС могут прислать
     * {@code C:\docs\a.pdf} или {@code ../a.pdf}.
     */
    static String fileName(String originalFileName) {
        if (originalFileName == null) {
            throw new IllegalArgumentException("Имя файла не указано");
        }
        int lastSeparator = Math.max(originalFileName.lastIndexOf('/'), originalFileName.lastIndexOf('\\'));
        String name = originalFileName.substring(lastSeparator + 1).strip();
        if (name.isEmpty() || name.equals(".") || name.equals("..")) {
            throw new IllegalArgumentException("Недопустимое имя файла: " + originalFileName);
        }
        return name;
    }

    /**
     * Приводит ключ из БД к каноническому виду. Записи, созданные до перехода на
     * {@link FileStorage}, хранят ключ с ведущим {@code /} — он отбрасывается.
     */
    static String normalize(String key) {
        if (key == null) {
            throw new IllegalArgumentException("Ключ файла не указан");
        }
        String normalized = key.startsWith("/") ? key.substring(1) : key;
        boolean invalid = normalized.isEmpty()
                || normalized.contains("\\")
                || Arrays.stream(normalized.split("/", -1))
                        .anyMatch(segment -> segment.isEmpty() || segment.equals(".") || segment.equals(".."));
        if (invalid) {
            throw new IllegalArgumentException("Недопустимый ключ файла: " + key);
        }
        return normalized;
    }
}
