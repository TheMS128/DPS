package com.project.docxtext;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

import java.util.ArrayList;
import java.util.List;

import static com.project.docxtext.Xml.A;
import static com.project.docxtext.Xml.M;
import static com.project.docxtext.Xml.MC;
import static com.project.docxtext.Xml.V;
import static com.project.docxtext.Xml.W;
import static com.project.docxtext.Xml.attr;
import static com.project.docxtext.Xml.child;
import static com.project.docxtext.Xml.children;

/**
 * Текст одного абзаца ({@code w:p}) в порядке документа: прогоны текста, табуляции и
 * переносы строк, формулы, гиперссылки, надписи; на месте рисунков и встроенных
 * объектов — заглушки. Коды полей и удалённый в режиме правки текст пропускаются.
 */
final class ParagraphText {

    private final ConversionContext context;
    private final StringBuilder out = new StringBuilder();

    private ParagraphText(ConversionContext context) {
        this.context = context;
    }

    static String read(Node paragraph, ConversionContext context) {
        ParagraphText reader = new ParagraphText(context);
        reader.walk(paragraph);
        return SymbolFont.fixPrivateUse(reader.out.toString());
    }

    private void walk(Node node) {
        for (Element e : children(node)) {
            String ns = e.getNamespaceURI();
            String name = e.getLocalName();
            if (M.equals(ns) && (name.equals("oMath") || name.equals("oMathPara"))) {
                out.append(OmmlToText.convert(e));
            } else if (MC.equals(ns) && name.equals("AlternateContent")) {
                // Один и тот же рисунок записан в двух вариантах: берём первый (mc:Choice).
                List<Element> variants = children(e);
                if (!variants.isEmpty()) {
                    walk(variants.getFirst());
                }
            } else if (W.equals(ns)) {
                wordElement(e, name);
            } else {
                walk(e);
            }
        }
    }

    private void wordElement(Element e, String name) {
        switch (name) {
            case "t" -> out.append(Xml.text(e));
            case "tab", "ptab" -> out.append('\t');
            case "br" -> {
                String type = attr(e, W, "type");
                if (type == null || type.equals("textWrapping")) {
                    out.append('\n');
                }
            }
            case "cr" -> out.append('\n');
            case "noBreakHyphen" -> out.append('-');
            case "sym" -> out.append(SymbolFont.fromSym(attr(e, W, "char"), attr(e, W, "font")));
            case "drawing", "pict" -> drawing(e);
            case "object" -> object(e);
            // Свойства, коды полей, удалённый текст, закладки и сноски текста не дают.
            case "pPr", "rPr", "instrText", "delText", "del", "moveFrom", "fldChar",
                 "bookmarkStart", "bookmarkEnd", "proofErr", "lastRenderedPageBreak",
                 "commentReference", "commentRangeStart", "commentRangeEnd",
                 "footnoteReference", "endnoteReference", "softHyphen" -> {
            }
            // r, hyperlink, ins, smartTag, sdt, sdtContent, fldSimple, customXml, moveTo…
            default -> walk(e);
        }
    }

    /** Рисунок или фигура: текст надписи, если он есть; иначе заглушка изображения. */
    private void drawing(Element e) {
        List<Element> textBoxes = Xml.descendants(e, W, "txbxContent");
        if (!textBoxes.isEmpty()) {
            List<String> texts = new ArrayList<>();
            for (Element box : textBoxes) {
                for (Element p : Xml.descendants(box, W, "p")) {
                    String text = read(p, context).strip();
                    if (!text.isEmpty()) {
                        texts.add(text);
                    }
                }
            }
            if (!texts.isEmpty()) {
                out.append(" [Надпись: ").append(String.join(" / ", texts)).append("] ");
                context.warn("Текст надписей (текстовых полей) вставлен в место их привязки");
            }
            return;
        }
        if (Xml.contains(e, A, "blip") || Xml.contains(e, V, "imagedata")) {
            int n = context.nextImage();
            out.append("[Изображение ").append(n).append(": содержимое недоступно]");
        } else {
            context.warn("Фигуры без текста (линии, стрелки, автофигуры) пропущены");
        }
    }

    /** Встроенный объект: формула старого редактора, диаграмма Visio и т. п. */
    private void object(Element e) {
        int n = context.nextObject();
        Element ole = child(e, Xml.O, "OLEObject");
        String progId = ole == null ? null : ole.getAttribute("ProgID");
        String kind = progId != null && progId.toLowerCase().contains("equation") ? "Встроенная формула" : "Встроенный объект";
        out.append("[").append(kind).append(" ").append(n).append(": содержимое недоступно]");
        context.warn("Встроенные объекты (OLE, старые редакторы формул) заменены заглушками");
    }
}
