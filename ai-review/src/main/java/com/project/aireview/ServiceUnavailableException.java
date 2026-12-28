package com.project.aireview;

/**
 * Недоступна модель или хранилище файлов. Работа ни при чём, поэтому попытка не засчитывается.
 */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
