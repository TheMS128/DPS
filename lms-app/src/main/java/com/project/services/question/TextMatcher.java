package com.project.services.question;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Сравнение введённого текста с допустимыми ответами.
 * <p>
 * Лишние пробелы и разница между «е» и «ё» не учитываются.
 */
final class TextMatcher {

    private TextMatcher() {
    }

    static boolean matchesAny(String given, List<String> accepted, boolean caseSensitive) {
        String normalized = normalize(given, caseSensitive);
        return accepted.stream().anyMatch(answer -> normalize(answer, caseSensitive).equals(normalized));
    }

    private static String normalize(String text, boolean caseSensitive) {
        String result = Normalizer.normalize(text, Normalizer.Form.NFKC)
                .replaceAll("\\s+", " ")
                .strip()
                .replace('ё', 'е')
                .replace('Ё', 'Е');
        return caseSensitive ? result : result.toLowerCase(Locale.ROOT);
    }
}
