package com.project.services.question;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Сравнение введённого текста с допустимыми ответами.
 * <p>
 * Лишние пробелы и разница между «е» и «ё» не учитываются. Опечатки прощаются по желанию преподавателя,
 * отдельно в каждом слове: чем длиннее слово, тем больше ошибок допустимо.
 */
final class TextMatcher {

    static final String CASE_AND_TYPOS_ERROR = "Нельзя одновременно учитывать регистр и прощать опечатки.";

    /**
     * Слова до этой длины сравниваются точно: одна буква отличает HTTP от HTTPS.
     */
    private static final int EXACT_LENGTH = 4;

    /**
     * В словах до этой длины прощается одна ошибка, в более длинных — две.
     */
    private static final int ONE_TYPO_LENGTH = 8;

    private TextMatcher() {
    }

    static boolean matchesAny(String given, List<String> accepted, boolean caseSensitive, boolean forgiveTypos) {
        String normalized = normalize(given, caseSensitive);
        return accepted.stream()
                .map(answer -> normalize(answer, caseSensitive))
                .anyMatch(answer -> answer.equals(normalized) || forgiveTypos && similar(normalized, answer));
    }

    private static String normalize(String text, boolean caseSensitive) {
        String result = Normalizer.normalize(text, Normalizer.Form.NFKC)
                .replaceAll("\\s+", " ")
                .strip()
                .replace('ё', 'е')
                .replace('Ё', 'Е');
        return caseSensitive ? result : result.toLowerCase(Locale.ROOT);
    }

    private static boolean similar(String given, String accepted) {
        String[] givenWords = given.split(" ");
        String[] acceptedWords = accepted.split(" ");
        if (givenWords.length != acceptedWords.length) {
            return false;
        }
        for (int i = 0; i < acceptedWords.length; i++) {
            if (!similarWords(givenWords[i], acceptedWords[i])) {
                return false;
            }
        }
        return true;
    }

    private static boolean similarWords(String given, String accepted) {
        if (given.equals(accepted)) {
            return true;
        }
        int allowed = accepted.length() <= ONE_TYPO_LENGTH ? 1 : 2;
        // Разница длин отсекается до подсчёта: студент может прислать очень длинное слово.
        if (Math.min(given.length(), accepted.length()) <= EXACT_LENGTH
                || Math.abs(given.length() - accepted.length()) > allowed
                || hasDigit(given) || hasDigit(accepted)) {
            return false;
        }
        return countTypos(given, accepted) <= allowed;
    }

    private static boolean hasDigit(String word) {
        return word.chars().anyMatch(Character::isDigit);
    }

    /**
     * Расстояние Дамерау — Левенштейна: лишняя, пропущенная или неверная буква
     * и перестановка двух соседних считаются одной ошибкой.
     */
    private static int countTypos(String given, String accepted) {
        int[][] typos = new int[given.length() + 1][accepted.length() + 1];
        for (int i = 0; i <= given.length(); i++) {
            typos[i][0] = i;
        }
        for (int j = 0; j <= accepted.length(); j++) {
            typos[0][j] = j;
        }
        for (int i = 1; i <= given.length(); i++) {
            for (int j = 1; j <= accepted.length(); j++) {
                int replaced = typos[i - 1][j - 1] + (given.charAt(i - 1) == accepted.charAt(j - 1) ? 0 : 1);
                typos[i][j] = Math.min(replaced, Math.min(typos[i - 1][j], typos[i][j - 1]) + 1);
                if (i > 1 && j > 1
                        && given.charAt(i - 1) == accepted.charAt(j - 2)
                        && given.charAt(i - 2) == accepted.charAt(j - 1)) {
                    typos[i][j] = Math.min(typos[i][j], typos[i - 2][j - 2] + 1);
                }
            }
        }
        return typos[given.length()][accepted.length()];
    }
}
