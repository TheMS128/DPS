package com.project.docxtext;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * Пространства имён Office Open XML и небольшие помощники для обхода DOM.
 * Обход идёт по DOM, а не по объектам POI: так элементы абзаца (текст, формулы,
 * гиперссылки, рисунки) встречаются в том порядке, в каком стоят в документе.
 */
final class Xml {

    static final String W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    static final String M = "http://schemas.openxmlformats.org/officeDocument/2006/math";
    static final String MC = "http://schemas.openxmlformats.org/markup-compatibility/2006";
    static final String A = "http://schemas.openxmlformats.org/drawingml/2006/main";
    static final String V = "urn:schemas-microsoft-com:vml";
    static final String O = "urn:schemas-microsoft-com:office:office";

    private Xml() {
    }

    /** Является ли узел элементом с данным пространством имён и локальным именем. */
    static boolean is(Node node, String ns, String localName) {
        return node.getNodeType() == Node.ELEMENT_NODE
                && ns.equals(node.getNamespaceURI())
                && localName.equals(node.getLocalName());
    }

    /** Дочерние элементы узла по порядку, без текстовых узлов. */
    static List<Element> children(Node node) {
        List<Element> result = new ArrayList<>();
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                result.add((Element) child);
            }
        }
        return result;
    }

    /** Первый дочерний элемент с данным именем или {@code null}. */
    static Element child(Node node, String ns, String localName) {
        for (Element child : children(node)) {
            if (is(child, ns, localName)) {
                return child;
            }
        }
        return null;
    }

    /** Все потомки с данным именем, в порядке документа. */
    static List<Element> descendants(Node node, String ns, String localName) {
        List<Element> result = new ArrayList<>();
        collect(node, ns, localName, result);
        return result;
    }

    private static void collect(Node node, String ns, String localName, List<Element> result) {
        for (Element child : children(node)) {
            if (is(child, ns, localName)) {
                result.add(child);
            }
            collect(child, ns, localName, result);
        }
    }

    /** Есть ли среди потомков элемент с данным именем. */
    static boolean contains(Node node, String ns, String localName) {
        for (Element child : children(node)) {
            if (is(child, ns, localName) || contains(child, ns, localName)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Текст элемента: значения всех текстовых узлов внутри. DOM от XmlBeans не реализует
     * {@code getTextContent()} (DOM Level 3), поэтому текст собирается вручную.
     */
    static String text(Node node) {
        StringBuilder out = new StringBuilder();
        appendText(node, out);
        return out.toString();
    }

    private static void appendText(Node node, StringBuilder out) {
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            short type = child.getNodeType();
            if (type == Node.TEXT_NODE || type == Node.CDATA_SECTION_NODE) {
                out.append(child.getNodeValue());
            } else if (type == Node.ELEMENT_NODE) {
                appendText(child, out);
            }
        }
    }

    /** Атрибут в пространстве имён элемента ({@code w:val}, {@code m:val}) или {@code null}, если его нет. */
    static String attr(Element element, String ns, String localName) {
        if (element == null) {
            return null;
        }
        String value = element.getAttributeNS(ns, localName);
        return value == null || value.isEmpty() ? null : value;
    }
}
