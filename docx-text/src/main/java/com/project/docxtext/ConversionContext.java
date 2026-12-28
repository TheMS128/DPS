package com.project.docxtext;

import java.util.ArrayList;
import java.util.List;

/** Счётчики и предупреждения, общие для всего документа во время одного преобразования. */
final class ConversionContext {

    private int images;
    private int objects;
    private final List<String> warnings = new ArrayList<>();

    /** Номер следующего изображения, начиная с 1. */
    int nextImage() {
        return ++images;
    }

    /** Номер следующего встроенного объекта, начиная с 1. */
    int nextObject() {
        return ++objects;
    }

    /** Добавляет предупреждение, если такого ещё нет. */
    void warn(String warning) {
        if (!warnings.contains(warning)) {
            warnings.add(warning);
        }
    }

    int images() {
        return images;
    }

    int objects() {
        return objects;
    }

    List<String> warnings() {
        return warnings;
    }
}
