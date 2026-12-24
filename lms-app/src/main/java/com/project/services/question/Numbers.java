package com.project.services.question;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Разбор чисел, введённых человеком.
 */
final class Numbers {

    /**
     * Экспоненциальная запись не принимается: число вида 1e999999999 заняло бы всю память при вычислениях.
     */
    private static final Pattern NUMBER = Pattern.compile("[+-]?\\d{1,30}(\\.\\d{1,30})?");

    private Numbers() {
    }

    /**
     * Разбирает число с точкой или запятой; пробелы между разрядами допустимы.
     *
     * @return число или {@code null}, если это не число
     */
    static BigDecimal parse(String text) {
        if (text == null) {
            return null;
        }
        String number = text.replaceAll("[\\s\\u00A0\\u202F]", "")
                .replace(',', '.')
                .replace('−', '-');
        return NUMBER.matcher(number).matches() ? new BigDecimal(number) : null;
    }
}
