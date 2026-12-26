package com.project.storage;

import java.nio.charset.StandardCharsets;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

/**
 * Приводит имена файлов от клиента к виду, который можно хранить и показывать.
 */
public final class FileNames {

    private static final String DEFAULT_NAME = "file";

    /** Длина колонок с именем файла в БД. */
    private static final int MAX_LENGTH = 255;
    private static final int MAX_EXTENSION_LENGTH = 20;

    /** Невидимые символы: среди них есть меняющие порядок букв, ими маскируют расширение. */
    private static final Pattern INVISIBLE = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]");

    /** Запрещены в именах Windows; одиночный суррогат нельзя записать в UTF-8. */
    private static final Pattern FORBIDDEN = Pattern.compile("[<>:\"|?*\\p{Cs}]");

    /** Windows отбрасывает точки и пробелы в конце имени. */
    private static final Pattern TRAILING = Pattern.compile("[.\\s]+$");

    private FileNames() {
    }

    /**
     * Оставляет от имени последний сегмент ({@code C:\docs\a.pdf}, {@code ../a.pdf}), убирает невидимые символы,
     * заменяет запрещённые на {@code _} и укорачивает имя, сохраняя расширение.
     *
     * @return непустое имя не длиннее 255 символов
     */
    public static String clean(String originalFileName) {
        String name = originalFileName == null ? "" : originalFileName;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        name = INVISIBLE.matcher(name).replaceAll("");
        name = FORBIDDEN.matcher(name).replaceAll("_");
        name = TRAILING.matcher(name).replaceAll("").strip();
        return name.isEmpty() ? DEFAULT_NAME : shorten(name, MAX_LENGTH, String::length);
    }

    /**
     * То же, но не длиннее заданного числа байт: файловые системы Linux ограничивают имя в байтах.
     */
    static String clean(String originalFileName, int maxBytes) {
        return shorten(clean(originalFileName), maxBytes, name -> name.getBytes(StandardCharsets.UTF_8).length);
    }

    private static String shorten(String name, int limit, ToIntFunction<String> length) {
        if (length.applyAsInt(name) <= limit) {
            return name;
        }
        int dot = name.lastIndexOf('.');
        boolean hasExtension = dot > 0 && name.length() - dot <= MAX_EXTENSION_LENGTH;
        String extension = hasExtension ? name.substring(dot) : "";
        String base = hasExtension ? name.substring(0, dot) : name;
        while (length.applyAsInt(base + extension) > limit) {
            base = base.substring(0, base.offsetByCodePoints(base.length(), -1));
        }
        return base + extension;
    }
}
