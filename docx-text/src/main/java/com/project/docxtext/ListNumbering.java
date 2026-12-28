package com.project.docxtext;

import org.apache.poi.xwpf.usermodel.XWPFAbstractNum;
import org.apache.poi.xwpf.usermodel.XWPFNumbering;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTLvl;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

/**
 * Восстанавливает номера автоматических списков. Word хранит номер не в тексте абзаца, а
 * в описании списка, поэтому без пересчёта пункты «1)», «а)» из задания пропадают.
 * Счётчики ведутся отдельно для каждого экземпляра списка (numId) и каждого уровня.
 */
final class ListNumbering {

    private static final int LEVELS = 9;
    private static final String RUSSIAN_LETTERS = "абвгдежзиклмнопрстуфхцчшщэюя";

    private final XWPFNumbering numbering;
    private final Map<BigInteger, int[]> counters = new HashMap<>();

    ListNumbering(XWPFNumbering numbering) {
        this.numbering = numbering;
    }

    /** Метка пункта с отступом по уровню («1) », «  а) », «- ») или {@code null}, если абзац не в списке. */
    String label(XWPFParagraph paragraph) {
        BigInteger numId = paragraph.getNumID();
        if (numId == null || numId.signum() == 0) {
            return null;
        }
        int level = paragraph.getNumIlvl() == null ? 0 : Math.min(paragraph.getNumIlvl().intValue(), LEVELS - 1);
        CTLvl definition = levelDefinition(numId, level);
        String format = definition == null || definition.getNumFmt() == null
                ? null : definition.getNumFmt().getVal().toString();
        String indent = "  ".repeat(level);
        if (format == null || format.equals("bullet") || format.equals("none")) {
            return indent + "- ";
        }
        int[] count = counters.computeIfAbsent(numId, id -> new int[LEVELS]);
        count[level] = count[level] == 0 ? start(paragraph, definition) : count[level] + 1;
        for (int deeper = level + 1; deeper < LEVELS; deeper++) {
            count[deeper] = 0;
        }
        String template = definition.getLvlText() == null || definition.getLvlText().getVal() == null
                ? "%" + (level + 1) + "." : definition.getLvlText().getVal();
        StringBuilder label = new StringBuilder(template);
        for (int l = 0; l <= level; l++) {
            String placeholder = "%" + (l + 1);
            int at = label.indexOf(placeholder);
            if (at >= 0) {
                label.replace(at, at + placeholder.length(), format(Math.max(count[l], 1), format));
            }
        }
        return indent + label + " ";
    }

    /**
     * Описание уровня списка из определения (abstractNum). Читается напрямую: методы POI
     * {@code getNumFmt()} возвращают {@code null}, если у абзаца не указан уровень явно.
     */
    private CTLvl levelDefinition(BigInteger numId, int level) {
        if (numbering == null) {
            return null;
        }
        BigInteger abstractId = numbering.getAbstractNumID(numId);
        XWPFAbstractNum abstractNum = abstractId == null ? null : numbering.getAbstractNum(abstractId);
        if (abstractNum == null) {
            return null;
        }
        for (CTLvl lvl : abstractNum.getCTAbstractNum().getLvlArray()) {
            if (lvl.getIlvl() != null && lvl.getIlvl().intValue() == level) {
                return lvl;
            }
        }
        return null;
    }

    /** Начальный номер уровня: переопределение в экземпляре списка, иначе из описания, иначе 1. */
    private static int start(XWPFParagraph paragraph, CTLvl definition) {
        BigInteger override = paragraph.getNumStartOverride();
        if (override != null) {
            return override.intValue();
        }
        return definition != null && definition.getStart() != null ? definition.getStart().getVal().intValue() : 1;
    }

    static String format(int n, String format) {
        return switch (format) {
            case "lowerLetter" -> letters(n, "abcdefghijklmnopqrstuvwxyz");
            case "upperLetter" -> letters(n, "ABCDEFGHIJKLMNOPQRSTUVWXYZ");
            case "russianLower" -> letters(n, RUSSIAN_LETTERS);
            case "russianUpper" -> letters(n, RUSSIAN_LETTERS.toUpperCase());
            case "lowerRoman" -> roman(n).toLowerCase();
            case "upperRoman" -> roman(n);
            case "decimalZero" -> n < 10 ? "0" + n : String.valueOf(n);
            default -> String.valueOf(n);
        };
    }

    /** Буквенная нумерация Word: после последней буквы — удвоение («aa», «bb»). */
    private static String letters(int n, String alphabet) {
        int size = alphabet.length();
        char letter = alphabet.charAt((n - 1) % size);
        return String.valueOf(letter).repeat((n - 1) / size + 1);
    }

    private static String roman(int n) {
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] digits = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder out = new StringBuilder();
        int rest = n;
        for (int i = 0; i < values.length; i++) {
            while (rest >= values[i]) {
                out.append(digits[i]);
                rest -= values[i];
            }
        }
        return out.toString();
    }
}
