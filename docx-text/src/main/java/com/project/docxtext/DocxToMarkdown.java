package com.project.docxtext;

import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFSDT;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.w3c.dom.Element;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.project.docxtext.Xml.W;
import static com.project.docxtext.Xml.attr;
import static com.project.docxtext.Xml.child;

/**
 * Преобразует документ Word (.docx) в Markdown, пригодный для языковой модели:
 * заголовки — {@code #}, листинги — блоки кода с сохранёнными отступами, пункты списков —
 * с восстановленными номерами, таблицы — таблицы Markdown, формулы — линейная запись,
 * изображения — заглушки с номером. Колонтитулы и сноски не переносятся.
 */
public final class DocxToMarkdown {

    private static final Pattern HEADING = Pattern.compile("(?:heading|заголовок)\\s*(\\d)");

    private final XWPFDocument document;
    private final ConversionContext context = new ConversionContext();
    private final CodeDetector codeDetector;
    private final ListNumbering numbering;
    private final List<String> lines = new ArrayList<>();

    /** Строки текущего листинга и пустые абзацы, отложенные до решения, внутри ли они листинга. */
    private final List<String> codeLines = new ArrayList<>();
    private int pendingBlankLines;

    private DocxToMarkdown(XWPFDocument document) {
        this.document = document;
        this.codeDetector = new CodeDetector(document.getStyles());
        this.numbering = new ListNumbering(document.getNumbering());
    }

    /** Читает документ из потока и возвращает его Markdown; поток не закрывается. */
    public static DocxText convert(InputStream docx) throws IOException {
        try (XWPFDocument document = new XWPFDocument(docx)) {
            return new DocxToMarkdown(document).run();
        }
    }

    private DocxText run() {
        for (IBodyElement element : document.getBodyElements()) {
            switch (element) {
                case XWPFParagraph paragraph -> paragraph(paragraph);
                case XWPFTable table -> {
                    flushCode();
                    table(table);
                }
                case XWPFSDT block -> {
                    flushCode();
                    addBlock(block.getContent().getText().strip());
                }
                default -> {
                }
            }
        }
        flushCode();
        while (!lines.isEmpty() && lines.getLast().isEmpty()) {
            lines.removeLast();
        }
        String markdown = String.join("\n", lines) + "\n";
        return new DocxText(markdown, context.images(), context.objects(), context.warnings());
    }

    private void paragraph(XWPFParagraph paragraph) {
        String text = ParagraphText.read(paragraph.getCTP().getDomNode(), context);
        int codeFrom = codeDetector.codeFromLine(paragraph);
        if (codeFrom == 0 || (!codeLines.isEmpty() && text.isBlank() && isEmptyCodeLine(paragraph))) {
            addCode(text);
            return;
        }
        if (text.isBlank()) {
            if (!codeLines.isEmpty()) {
                pendingBlankLines++;
            }
            return;
        }
        flushCode();
        String[] textLines = text.split("\n", -1);
        if (codeFrom > 0 && codeFrom < textLines.length) {
            // «Листинг:» и начало кода в одном абзаце: подпись — текстом, остальное — в листинг.
            addBlock(String.join("\n", Arrays.copyOfRange(textLines, 0, codeFrom)).strip());
            addCode(String.join("\n", Arrays.copyOfRange(textLines, codeFrom, textLines.length)));
            return;
        }
        int level = headingLevel(paragraph);
        if (level > 0) {
            addBlock("#".repeat(level) + " " + text.strip().replace('\n', ' '));
            return;
        }
        String label = numbering.label(paragraph);
        addBlock(label == null ? text.strip() : label + text.strip());
    }

    /** Пустой абзац моноширинным шрифтом внутри листинга — пустая строка кода. */
    private boolean isEmptyCodeLine(XWPFParagraph paragraph) {
        Element props = child(paragraph.getCTP().getDomNode(), W, "pPr");
        Element runProps = props == null ? null : child(props, W, "rPr");
        Element fonts = runProps == null ? null : child(runProps, W, "rFonts");
        String font = attr(fonts, W, "ascii");
        return font != null && CodeDetector.isMonospace(font);
    }

    private void addCode(String text) {
        for (int i = 0; i < pendingBlankLines; i++) {
            codeLines.add("");
        }
        pendingBlankLines = 0;
        for (String line : text.split("\n", -1)) {
            codeLines.add(line.stripTrailing());
        }
    }

    /** Закрывает текущий листинг блоком кода; пустые строки по краям отбрасываются. */
    private void flushCode() {
        pendingBlankLines = 0;
        while (!codeLines.isEmpty() && codeLines.getFirst().isBlank()) {
            codeLines.removeFirst();
        }
        while (!codeLines.isEmpty() && codeLines.getLast().isBlank()) {
            codeLines.removeLast();
        }
        if (codeLines.isEmpty()) {
            return;
        }
        String fence = fenceFor(codeLines);
        lines.add(fence);
        lines.addAll(codeLines);
        lines.add(fence);
        lines.add("");
        codeLines.clear();
    }

    /** Ограничитель блока длиннее любой серии обратных кавычек внутри кода. */
    private static String fenceFor(List<String> code) {
        int longest = 0;
        Matcher matcher = Pattern.compile("`+").matcher(String.join("\n", code));
        while (matcher.find()) {
            longest = Math.max(longest, matcher.group().length());
        }
        return "`".repeat(Math.max(3, longest + 1));
    }

    private void addBlock(String text) {
        if (!text.isEmpty()) {
            lines.add(text);
            lines.add("");
        }
    }

    /** Уровень заголовка по имени стиля («heading 2», «Заголовок 2», «Title») или 0. */
    private int headingLevel(XWPFParagraph paragraph) {
        String styleId = paragraph.getStyle();
        if (styleId == null || document.getStyles() == null) {
            return 0;
        }
        XWPFStyle style = document.getStyles().getStyle(styleId);
        String name = (style == null || style.getName() == null ? styleId : style.getName()).toLowerCase(Locale.ROOT);
        if (name.equals("title") || name.equals("название")) {
            return 1;
        }
        Matcher matcher = HEADING.matcher(name);
        return matcher.find() ? Math.min(Integer.parseInt(matcher.group(1)), 6) : 0;
    }

    /** Таблица Markdown; объединённые по горизонтали ячейки дополняются пустыми. */
    private void table(XWPFTable table) {
        List<List<String>> rows = new ArrayList<>();
        int columns = 0;
        for (XWPFTableRow row : table.getRows()) {
            List<String> cells = new ArrayList<>();
            for (XWPFTableCell cell : row.getTableCells()) {
                cells.add(cellText(cell));
                for (int extra = 1; extra < gridSpan(cell); extra++) {
                    cells.add("");
                }
            }
            columns = Math.max(columns, cells.size());
            rows.add(cells);
        }
        if (rows.isEmpty() || columns == 0) {
            return;
        }
        for (int r = 0; r < rows.size(); r++) {
            List<String> cells = rows.get(r);
            while (cells.size() < columns) {
                cells.add("");
            }
            lines.add("| " + String.join(" | ", cells) + " |");
            if (r == 0) {
                lines.add("|" + " --- |".repeat(columns));
            }
        }
        lines.add("");
    }

    /** Текст ячейки: абзацы через «<br>», вложенные таблицы — построчно через «; ». */
    private String cellText(XWPFTableCell cell) {
        List<String> parts = new ArrayList<>();
        for (IBodyElement element : cell.getBodyElements()) {
            if (element instanceof XWPFParagraph paragraph) {
                String text = ParagraphText.read(paragraph.getCTP().getDomNode(), context).strip();
                String label = numbering.label(paragraph);
                if (!text.isEmpty()) {
                    parts.add(label == null ? text : label.strip() + " " + text);
                }
            } else if (element instanceof XWPFTable nested) {
                context.warn("Вложенные таблицы записаны в ячейку одной строкой");
                for (XWPFTableRow row : nested.getRows()) {
                    List<String> cells = new ArrayList<>();
                    for (XWPFTableCell nestedCell : row.getTableCells()) {
                        cells.add(cellText(nestedCell));
                    }
                    parts.add(String.join(" ; ", cells));
                }
            }
        }
        return String.join("<br>", parts).replace("|", "\\|").replace("\n", "<br>");
    }

    private static int gridSpan(XWPFTableCell cell) {
        var props = cell.getCTTc().getTcPr();
        return props == null || props.getGridSpan() == null ? 1 : props.getGridSpan().getVal().intValue();
    }
}
