package com.project.docxtext;

import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFStyles;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static com.project.docxtext.Xml.W;
import static com.project.docxtext.Xml.attr;
import static com.project.docxtext.Xml.child;

/**
 * Определяет, что абзац — строка листинга кода. В отчётах код оформляют двумя способами:
 * стилем абзаца («Листинг», «Code», «Plain Text») или моноширинным шрифтом прогонов
 * (чаще всего Courier New). Абзац считается кодом, если таков стиль либо весь его
 * непустой текст набран моноширинным шрифтом.
 */
final class CodeDetector {

    private static final List<String> CODE_STYLE_MARKERS =
            List.of("code", "код", "listing", "листинг", "source", "plain text", "html preformatted");

    private static final List<String> MONOSPACE_MARKERS = List.of(
            "mono", "courier", "consolas", "console", "cascadia", "menlo", "monaco",
            "inconsolata", "fira code", "source code", "jetbrains");

    private final XWPFStyles styles;

    CodeDetector(XWPFStyles styles) {
        this.styles = styles;
    }

    /** Абзац целиком — строка кода. */
    boolean isCode(XWPFParagraph paragraph) {
        return codeFromLine(paragraph) == 0;
    }

    /**
     * С какой строки абзаца (строки разделены переносами {@code w:br}) начинается код:
     * 0 — весь абзац код; k &gt; 0 — первые k строк обычный текст, остальные набраны
     * моноширинным шрифтом (подпись «Листинг:» и первая строка кода в одном абзаце);
     * -1 — кода нет.
     */
    int codeFromLine(XWPFParagraph paragraph) {
        if (hasCodeStyle(paragraph.getStyle())) {
            return 0;
        }
        String paragraphFont = styleFont(paragraph.getStyle());
        int line = 0;
        int lastProseLine = -1;
        int lastCodeLine = -1;
        for (Element run : Xml.descendants(paragraph.getCTP().getDomNode(), W, "r")) {
            boolean monospace = isMonospace(runFont(run, paragraphFont));
            for (Element part : Xml.children(run)) {
                if (Xml.is(part, W, "t") && !Xml.text(part).isBlank()) {
                    if (monospace) {
                        lastCodeLine = Math.max(lastCodeLine, line);
                    } else {
                        lastProseLine = line;
                    }
                } else if (isLineBreak(part)) {
                    line++;
                }
            }
        }
        if (lastCodeLine < 0) {
            return -1;
        }
        if (lastProseLine < 0) {
            return 0;
        }
        // Строка с обычным текстом — не код, даже если часть её моноширинная («Листинг л/р 10:»).
        // Код — хвост абзаца после последней такой строки, где весь текст моноширинный.
        return lastCodeLine > lastProseLine ? lastProseLine + 1 : -1;
    }

    private static boolean isLineBreak(Element part) {
        if (Xml.is(part, W, "cr")) {
            return true;
        }
        if (!Xml.is(part, W, "br")) {
            return false;
        }
        String type = attr(part, W, "type");
        return type == null || type.equals("textWrapping");
    }

    static boolean isMonospace(String font) {
        if (font == null) {
            return false;
        }
        String name = font.toLowerCase(Locale.ROOT);
        return MONOSPACE_MARKERS.stream().anyMatch(name::contains);
    }

    private boolean hasCodeStyle(String styleId) {
        for (XWPFStyle style : styleChain(styleId)) {
            String name = (style.getName() == null ? style.getStyleId() : style.getName()).toLowerCase(Locale.ROOT);
            if (CODE_STYLE_MARKERS.stream().anyMatch(name::contains)) {
                return true;
            }
        }
        return false;
    }

    /** Шрифт прогона: свой, иначе символьного стиля, иначе стиля абзаца. */
    private String runFont(Element run, String paragraphFont) {
        Element props = child(run, W, "rPr");
        String own = fontOf(props);
        if (own != null) {
            return own;
        }
        Element runStyle = props == null ? null : child(props, W, "rStyle");
        String styleFont = runStyle == null ? null : styleFont(attr(runStyle, W, "val"));
        return styleFont != null ? styleFont : paragraphFont;
    }

    /** Шрифт, заданный в стиле или в стилях, на которых он основан. */
    private String styleFont(String styleId) {
        for (XWPFStyle style : styleChain(styleId)) {
            Node node = style.getCTStyle().getDomNode();
            String font = fontOf(child(node, W, "rPr"));
            if (font != null) {
                return font;
            }
        }
        return null;
    }

    private static String fontOf(Element runProps) {
        Element fonts = runProps == null ? null : child(runProps, W, "rFonts");
        if (fonts == null) {
            return null;
        }
        String ascii = attr(fonts, W, "ascii");
        return ascii != null ? ascii : attr(fonts, W, "hAnsi");
    }

    private static String runText(Element run) {
        StringBuilder text = new StringBuilder();
        for (Element t : Xml.descendants(run, W, "t")) {
            text.append(Xml.text(t));
        }
        return text.toString();
    }

    /** Стиль и все стили, на которых он основан (basedOn), без зацикливания. */
    private List<XWPFStyle> styleChain(String styleId) {
        List<XWPFStyle> chain = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String id = styleId;
        while (id != null && styles != null && seen.add(id)) {
            XWPFStyle style = styles.getStyle(id);
            if (style == null) {
                break;
            }
            chain.add(style);
            id = style.getBasisStyleID();
        }
        return chain;
    }
}
