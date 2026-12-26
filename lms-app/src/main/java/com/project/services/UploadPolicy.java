package com.project.services;

import com.project.storage.FileNames;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Какие файлы можно приложить к лекции, лабораторной и решению.
 * <p>
 * Список общий для всего приложения: {@code lms.upload.allowed-extensions}.
 */
@Component
public class UploadPolicy {

    private final List<String> extensions;

    public UploadPolicy(@Value("${lms.upload.allowed-extensions}") List<String> extensions) {
        this.extensions = extensions.stream().map(extension -> extension.toLowerCase(Locale.ROOT)).toList();
    }

    /**
     * Проверяет все файлы сразу, чтобы при отказе ни один из них не попал в хранилище.
     *
     * @param files файлы из формы, пустые пропускаются; может быть {@code null}.
     * @throws UnsupportedFileTypeException если хотя бы один файл не подходит.
     */
    public void check(Collection<MultipartFile> files) {
        if (files == null) {
            return;
        }
        String rejected = files.stream()
                .filter(file -> !file.isEmpty())
                .map(file -> FileNames.clean(file.getOriginalFilename()))
                .filter(name -> !isAllowed(name))
                .collect(Collectors.joining(", "));
        if (!rejected.isEmpty()) {
            throw new UnsupportedFileTypeException("Файлы такого типа не принимаются: " + rejected
                    + ". Если файл нужен, приложите его в архиве.");
        }
    }

    /**
     * Значение атрибута {@code accept} для поля выбора файлов.
     */
    public String getAccept() {
        return extensions.stream().map(extension -> "." + extension).collect(Collectors.joining(","));
    }

    private boolean isAllowed(String name) {
        int dot = name.lastIndexOf('.');
        return dot >= 0 && extensions.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }
}
