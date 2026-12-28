package com.project.aireview.content;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Убирает из текста работы то, что действует на модель в обход смысла: невидимые символы и служебные токены.
 */
final class Sanitizer {

    /** Символы Unicode Tags и нулевой ширины: человек их не видит, а модель может прочитать. */
    private static final Pattern INVISIBLE = Pattern.compile("[\\x{E0000}-\\x{E007F}\\x{200B}-\\x{200F}\\x{2060}-\\x{2064}\\x{FEFF}]");

    /** Служебные токены вида {@code <|end|>} ломают разбор ответа модели. */
    private static final Pattern TOKEN = Pattern.compile("<\\|([A-Za-z_]+)\\|>");

    private Sanitizer() {
    }

    static String clean(String text, List<String> warnings) {
        String result = INVISIBLE.matcher(text).replaceAll("");
        if (result.length() != text.length()) {
            warnings.add("В тексте были невидимые символы");
        }
        String escaped = TOKEN.matcher(result).replaceAll("<│$1│>");
        if (!escaped.equals(result)) {
            warnings.add("В тексте были служебные токены языковой модели");
        }
        return escaped;
    }
}
