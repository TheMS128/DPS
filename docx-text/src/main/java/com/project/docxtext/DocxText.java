package com.project.docxtext;

import java.util.List;

/**
 * Результат преобразования документа Word в Markdown.
 *
 * @param markdown       текст документа в Markdown
 * @param imageCount     сколько изображений заменено заглушками: их содержимое модели недоступно
 * @param objectCount    сколько встроенных объектов (OLE, старые редакторы формул) заменено заглушками
 * @param warnings       что потеряно или упрощено при преобразовании, без повторов
 */
public record DocxText(String markdown, int imageCount, int objectCount, List<String> warnings) {

    public DocxText {
        warnings = List.copyOf(warnings);
    }
}
