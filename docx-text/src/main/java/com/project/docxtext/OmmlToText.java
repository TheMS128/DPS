package com.project.docxtext;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static com.project.docxtext.Xml.M;
import static com.project.docxtext.Xml.attr;
import static com.project.docxtext.Xml.child;
import static com.project.docxtext.Xml.children;

/**
 * Формулы Word (Office Math, OMML) в линейную запись: дробь — {@code (a)/(b)}, степень —
 * {@code x^(2)}, корень — {@code √(x)}, система — {@code { a; b }}. Если извлечь из формулы
 * только текст, {@code (x−2)²+6} превращается в «x-22+6», и модель видит другую функцию.
 */
final class OmmlToText {

    /** Простое выражение не берётся в скобки: число, имя, одна буква. */
    private static final Pattern SIMPLE = Pattern.compile("[\\p{L}\\p{N}.,′'∞]+");

    private OmmlToText() {
    }

    /** Преобразует элемент {@code m:oMath} или {@code m:oMathPara}. */
    static String convert(Node math) {
        return normalizeSpaces(node(math, false));
    }

    private static String node(Node node, boolean inEquationArray) {
        StringBuilder out = new StringBuilder();
        for (Element element : children(node)) {
            out.append(element(element, inEquationArray));
        }
        return out.toString();
    }

    private static String element(Element e, boolean inEquationArray) {
        if (!M.equals(e.getNamespaceURI())) {
            // w:r внутри формулы (обычный текст) и прочие обёртки: берём их текст.
            return "t".equals(e.getLocalName()) ? text(e, inEquationArray) : node(e, inEquationArray);
        }
        return switch (e.getLocalName()) {
            case "t" -> text(e, inEquationArray);
            case "oMathPara", "oMath", "r", "e", "box", "borderBox", "phant" -> node(e, inEquationArray);
            case "f" -> wrap(part(e, "num")) + "/" + wrap(part(e, "den"));
            case "sSup" -> part(e, "e") + "^" + wrap(part(e, "sup"));
            case "sSub" -> part(e, "e") + "_" + wrap(part(e, "sub"));
            case "sSubSup" -> part(e, "e") + "_" + wrap(part(e, "sub")) + "^" + wrap(part(e, "sup"));
            case "sPre" -> "_" + wrap(part(e, "sub")) + "^" + wrap(part(e, "sup")) + part(e, "e");
            case "rad" -> radical(e);
            case "d" -> delimiter(e);
            case "eqArr" -> equationArray(e);
            case "nary" -> nary(e);
            case "func" -> function(e);
            case "limLow" -> part(e, "e") + "_" + wrap(part(e, "lim"));
            case "limUpp" -> part(e, "e") + "^" + wrap(part(e, "lim"));
            case "bar" -> "bar(" + part(e, "e") + ")";
            case "acc" -> part(e, "e") + accent(e);
            case "groupChr" -> part(e, "e");
            case "m" -> matrix(e);
            // Свойства (fPr, ctrlPr, naryPr и т. п.) текста не содержат.
            default -> e.getLocalName().endsWith("Pr") ? "" : node(e, inEquationArray);
        };
    }

    private static String text(Element t, boolean inEquationArray) {
        String text = SymbolFont.fixPrivateUse(Xml.text(t));
        // В строках системы «&» — знак выравнивания, а не часть формулы.
        return inEquationArray ? text.replace("&", "") : text;
    }

    /** Текст дочернего элемента-аргумента ({@code m:num}, {@code m:e}…), пусто, если его нет. */
    private static String part(Element e, String name) {
        Element arg = child(e, M, name);
        return arg == null ? "" : node(arg, false).strip();
    }

    private static String wrap(String s) {
        return SIMPLE.matcher(s).matches() ? s : "(" + s + ")";
    }

    private static String radical(Element e) {
        String degree = part(e, "deg");
        String base = part(e, "e");
        return degree.isEmpty() ? "√(" + base + ")" : "root(" + degree + ", " + base + ")";
    }

    private static String delimiter(Element e) {
        Element props = child(e, M, "dPr");
        String begin = charProperty(props, "begChr", "(");
        String separator = charProperty(props, "sepChr", "|");
        String end = charProperty(props, "endChr", ")");
        List<String> parts = new ArrayList<>();
        for (Element arg : children(e)) {
            if (Xml.is(arg, M, "e")) {
                parts.add(node(arg, false).strip());
            }
        }
        return begin + String.join(separator, parts) + end;
    }

    /** Система или кусочная функция: строки через «;», выравнивание «&» убирается. */
    private static String equationArray(Element e) {
        List<String> rows = new ArrayList<>();
        for (Element row : children(e)) {
            if (Xml.is(row, M, "e")) {
                rows.add(normalizeSpaces(node(row, true)).strip());
            }
        }
        return " " + String.join("; ", rows) + " ";
    }

    private static String nary(Element e) {
        String operator = charProperty(child(e, M, "naryPr"), "chr", "∫");
        StringBuilder out = new StringBuilder(operator);
        String sub = part(e, "sub");
        String sup = part(e, "sup");
        if (!sub.isEmpty()) {
            out.append("_").append(wrap(sub));
        }
        if (!sup.isEmpty()) {
            out.append("^").append(wrap(sup));
        }
        return out.append(" ").append(part(e, "e")).toString();
    }

    private static String function(Element e) {
        String name = part(e, "fName");
        String argument = part(e, "e");
        return argument.startsWith("(") ? name + argument : name + "(" + argument + ")";
    }

    private static String accent(Element e) {
        String mark = charProperty(child(e, M, "accPr"), "chr", "̂");
        return mark;
    }

    private static String matrix(Element e) {
        List<String> rows = new ArrayList<>();
        for (Element row : children(e)) {
            if (Xml.is(row, M, "mr")) {
                List<String> cells = new ArrayList<>();
                for (Element cell : children(row)) {
                    if (Xml.is(cell, M, "e")) {
                        cells.add(node(cell, false).strip());
                    }
                }
                rows.add("[" + String.join(", ", cells) + "]");
            }
        }
        return "[" + String.join("; ", rows) + "]";
    }

    /** Значение свойства-символа, например {@code m:begChr}; пустое значение — символа нет. */
    private static String charProperty(Element props, String name, String defaultValue) {
        Element property = props == null ? null : child(props, M, name);
        if (property == null) {
            return defaultValue;
        }
        String value = attr(property, M, "val");
        return value == null ? "" : value;
    }

    private static String normalizeSpaces(String s) {
        return s.replaceAll("[ \\u00A0]{2,}", " ");
    }
}
