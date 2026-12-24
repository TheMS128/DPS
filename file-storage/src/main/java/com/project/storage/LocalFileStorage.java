package com.project.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Хранение в каталоге на локальном диске. Для разработки без внешнего хранилища.
 */
@Slf4j
final class LocalFileStorage implements FileStorage {

    private final Path root;

    LocalFileStorage(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    @Override
    public String store(String directory, String originalFileName, InputStream content, long size) {
        String key = StorageKeys.newKey(directory, originalFileName);
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(content, target);
        } catch (IOException e) {
            throw new FileStorageException("Не удалось сохранить файл " + key, e);
        }
        return key;
    }

    @Override
    public Resource load(String key) {
        Path file = resolve(StorageKeys.normalize(key));
        if (!Files.isRegularFile(file)) {
            throw new StoredFileNotFoundException(key);
        }
        return new FileSystemResource(file);
    }

    @Override
    public void delete(String key) {
        Path file = resolve(StorageKeys.normalize(key));
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Failed to delete stored file {}", key, e);
        }
    }

    /** На Windows ключ вида {@code C:/x} разрешился бы в абсолютный путь — отсекаем. */
    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Ключ указывает за пределы хранилища: " + key);
        }
        return path;
    }
}
