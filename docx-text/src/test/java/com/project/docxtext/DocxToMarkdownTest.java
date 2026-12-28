package com.project.docxtext;

import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.Document;
import org.apache.poi.xwpf.usermodel.XWPFAbstractNum;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFNumbering;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTLvl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STNumberFormat;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.Base64;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class DocxToMarkdownTest {

    /** PNG 1×1 пиксель. */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    private static DocxText convert(Consumer<XWPFDocument> build) throws IOException {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            build.accept(doc);
            doc.write(out);
            return DocxToMarkdown.convert(new ByteArrayInputStream(out.toByteArray()));
        }
    }

    private static void text(XWPFDocument doc, String text) {
        doc.createParagraph().createRun().setText(text);
    }

    private static void code(XWPFDocument doc, String line) {
        XWPFRun run = doc.createParagraph().createRun();
        run.setFontFamily("Courier New");
        run.setText(line);
    }

    @Test
    void monospaceParagraphsBecomeOneCodeBlockWithIndentation() throws IOException {
        DocxText result = convert(doc -> {
            text(doc, "Листинг:");
            code(doc, "def f(x):");
            code(doc, "    if x > 0:");
            doc.createParagraph();
            code(doc, "        return x");
            text(doc, "Рисунок 1 – Результат");
        });
        assertThat(result.markdown()).isEqualTo("""
                Листинг:

                ```
                def f(x):
                    if x > 0:

                        return x
                ```

                Рисунок 1 – Результат
                """);
    }

    @Test
    void captionAndFirstCodeLineInOneParagraphAreSplit() throws IOException {
        DocxText result = convert(doc -> {
            XWPFParagraph p = doc.createParagraph();
            p.createRun().setText("Листинг л/р 10:");
            XWPFRun codeRun = p.createRun();
            codeRun.setFontFamily("Courier New");
            codeRun.addBreak();
            codeRun.setText("let a = 1;");
            code(doc, "let b = 2;");
        });
        assertThat(result.markdown()).isEqualTo("""
                Листинг л/р 10:

                ```
                let a = 1;
                let b = 2;
                ```
                """);
    }

    @Test
    void tabsAndLineBreaksInsideCodeAreKept() throws IOException {
        DocxText result = convert(doc -> {
            XWPFRun run = doc.createParagraph().createRun();
            run.setFontFamily("Consolas");
            run.setText("{");
            run.addBreak();
            run.addTab();
            run.setText("x++;");
            run.addBreak();
            run.setText("}");
        });
        assertThat(result.markdown()).isEqualTo("```\n{\n\tx++;\n}\n```\n");
    }

    @Test
    void headingStyleBecomesMarkdownHeading() throws IOException {
        DocxText result = convert(doc -> {
            CTStyle ctStyle = CTStyle.Factory.newInstance();
            ctStyle.setStyleId("Heading2");
            ctStyle.addNewName().setVal("heading 2");
            ctStyle.setType(STStyleType.PARAGRAPH);
            doc.createStyles().addStyle(new XWPFStyle(ctStyle));
            XWPFParagraph heading = doc.createParagraph();
            heading.setStyle("Heading2");
            heading.createRun().setText("Выполнение работы");
            text(doc, "Текст.");
        });
        assertThat(result.markdown()).isEqualTo("## Выполнение работы\n\nТекст.\n");
    }

    @Test
    void automaticNumberingIsRestored() throws IOException {
        DocxText result = convert(doc -> {
            CTAbstractNum abstractNum = CTAbstractNum.Factory.newInstance();
            abstractNum.setAbstractNumId(BigInteger.ZERO);
            CTLvl level = abstractNum.addNewLvl();
            level.setIlvl(BigInteger.ZERO);
            level.addNewStart().setVal(BigInteger.ONE);
            level.addNewNumFmt().setVal(STNumberFormat.DECIMAL);
            level.addNewLvlText().setVal("%1)");
            XWPFNumbering numbering = doc.createNumbering();
            BigInteger abstractId = numbering.addAbstractNum(new XWPFAbstractNum(abstractNum));
            BigInteger numId = numbering.addNum(abstractId);
            for (String item : new String[] {"Создать проект", "Добавить слой"}) {
                XWPFParagraph p = doc.createParagraph();
                p.setNumID(numId);
                p.createRun().setText(item);
            }
        });
        assertThat(result.markdown()).isEqualTo("1) Создать проект\n\n2) Добавить слой\n");
    }

    @Test
    void tableBecomesMarkdownTableWithEscapedPipes() throws IOException {
        DocxText result = convert(doc -> {
            XWPFTable table = doc.createTable(2, 2);
            table.getRow(0).getCell(0).setText("Вход");
            table.getRow(0).getCell(1).setText("Выход");
            table.getRow(1).getCell(0).setText("a|b");
            table.getRow(1).getCell(1).setText("2");
        });
        assertThat(result.markdown()).isEqualTo("""
                | Вход | Выход |
                | --- | --- |
                | a\\|b | 2 |
                """);
    }

    @Test
    void imagesBecomeNumberedPlaceholders() throws Exception {
        DocxText result = convert(doc -> {
            try {
                for (int i = 0; i < 2; i++) {
                    doc.createParagraph().createRun().addPicture(new ByteArrayInputStream(PNG),
                            Document.PICTURE_TYPE_PNG, "shot.png", Units.toEMU(10), Units.toEMU(10));
                    text(doc, "Рисунок " + (i + 1));
                }
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        assertThat(result.imageCount()).isEqualTo(2);
        assertThat(result.markdown()).isEqualTo("""
                [Изображение 1: содержимое недоступно]

                Рисунок 1

                [Изображение 2: содержимое недоступно]

                Рисунок 2
                """);
    }

    @Test
    void symbolFontCharactersAreTranslated() {
        assertThat(SymbolFont.fromSym("F0A3", "Symbol")).isEqualTo("≤");
        assertThat(SymbolFont.fromSym("F070", "Symbol")).isEqualTo("π");
        assertThat(SymbolFont.fixPrivateUse("x  0")).isEqualTo("x ≥ 0");
        assertThat(SymbolFont.fromSym("F0A7", "Wingdings")).isEqualTo("•");
    }

    @Test
    void listLettersFollowWordRules() {
        assertThat(ListNumbering.format(2, "russianLower")).isEqualTo("б");
        assertThat(ListNumbering.format(29, "lowerLetter")).isEqualTo("cc");
        assertThat(ListNumbering.format(4, "upperRoman")).isEqualTo("IV");
    }
}
