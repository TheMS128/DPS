package com.project.docxtext;

import java.util.Map;

/**
 * Перевод символов шрифта Symbol в Unicode. Старые документы вставляют греческие буквы и
 * знаки (≤, ≠, √) через {@code w:sym} или как символы из области U+F020–U+F0FF; без
 * перевода модель увидела бы «?» или мусор вместо знака неравенства.
 */
final class SymbolFont {

    private static final String LATIN = "ABCDEFGHIKLMNOPQRSTUWXYZabcdefghijklmnopqrstuvwxyz";
    private static final String GREEK = "ΑΒΧΔΕΦΓΗΙΚΛΜΝΟΠΘΡΣΤΥΩΞΨΖαβχδεφγηιϕκλμνοπθρστυϖωξψζ";

    private static final Map<Integer, String> SIGNS = Map.ofEntries(
            Map.entry(0x22, "∀"), Map.entry(0x24, "∃"), Map.entry(0x2D, "−"), Map.entry(0x40, "≅"),
            Map.entry(0x5E, "⊥"), Map.entry(0xA3, "≤"), Map.entry(0xA5, "∞"), Map.entry(0xAB, "↔"),
            Map.entry(0xAC, "←"), Map.entry(0xAD, "↑"), Map.entry(0xAE, "→"), Map.entry(0xAF, "↓"),
            Map.entry(0xB0, "°"), Map.entry(0xB1, "±"), Map.entry(0xB3, "≥"), Map.entry(0xB4, "×"),
            Map.entry(0xB5, "∝"), Map.entry(0xB6, "∂"), Map.entry(0xB7, "•"), Map.entry(0xB8, "÷"),
            Map.entry(0xB9, "≠"), Map.entry(0xBA, "≡"), Map.entry(0xBB, "≈"), Map.entry(0xC5, "⊕"),
            Map.entry(0xC6, "∅"), Map.entry(0xC7, "∩"), Map.entry(0xC8, "∪"), Map.entry(0xCE, "∈"),
            Map.entry(0xCF, "∉"), Map.entry(0xD6, "√"), Map.entry(0xD7, "⋅"), Map.entry(0xD8, "¬"),
            Map.entry(0xD9, "∧"), Map.entry(0xDA, "∨"), Map.entry(0xDB, "⇔"), Map.entry(0xDE, "⇒"),
            Map.entry(0xE5, "∑"), Map.entry(0xF2, "∫"));

    private SymbolFont() {
    }

    /**
     * Символ по коду из атрибута {@code w:char} (шестнадцатеричная строка, например «F0B3»).
     * Для шрифтов Wingdings это почти всегда маркер списка.
     */
    static String fromSym(String hexCode, String font) {
        if (hexCode == null) {
            return "";
        }
        int code;
        try {
            code = Integer.parseInt(hexCode, 16) & 0xFF;
        } catch (NumberFormatException e) {
            return "";
        }
        if (font != null && font.toLowerCase().startsWith("wingdings")) {
            return "•";
        }
        return map(code);
    }

    /** Заменяет символы шрифта Symbol из частной области Unicode (U+F020–U+F0FF). */
    static String fixPrivateUse(String text) {
        StringBuilder out = null;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0xF020 && c <= 0xF0FF) {
                if (out == null) {
                    out = new StringBuilder(text.substring(0, i));
                }
                out.append(map(c & 0xFF));
            } else if (out != null) {
                out.append(c);
            }
        }
        return out == null ? text : out.toString();
    }

    private static String map(int code) {
        String sign = SIGNS.get(code);
        if (sign != null) {
            return sign;
        }
        int letter = LATIN.indexOf((char) code);
        if (letter >= 0) {
            return String.valueOf(GREEK.charAt(letter));
        }
        return code >= 0x20 && code < 0x7F ? String.valueOf((char) code) : "?";
    }
}
