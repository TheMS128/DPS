package com.project.storage;

/**
 * Хранилище недоступно или отказало в операции.
 */
public class FileStorageException extends RuntimeException {

    public FileStorageException(String message, Throwable cause) {
        super(message, cause);
    }

    protected FileStorageException(String message) {
        super(message);
    }
}
