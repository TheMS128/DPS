package com.project.services;

/**
 * Файл такого типа не принимается. Сообщение показывается пользователю.
 */
public class UnsupportedFileTypeException extends RuntimeException {

    public UnsupportedFileTypeException(String message) {
        super(message);
    }
}
