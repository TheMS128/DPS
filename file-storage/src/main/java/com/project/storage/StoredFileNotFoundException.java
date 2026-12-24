package com.project.storage;

/**
 * Файла с запрошенным ключом в хранилище нет.
 */
public class StoredFileNotFoundException extends FileStorageException {

    public StoredFileNotFoundException(String key) {
        super("Файл не найден в хранилище: " + key);
    }
}
