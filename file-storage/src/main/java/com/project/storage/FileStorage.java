package com.project.storage;

import org.springframework.core.io.Resource;

import java.io.InputStream;

/**
 * Хранилище загруженных файлов (лекции, задания и решения лабораторных).
 * <p>
 * Файл адресуется ключом вида {@code directory/uuid_имя}, который генерирует само хранилище.
 * Ключ сохраняется в БД рядом с оригинальным именем файла.
 */
public interface FileStorage {

    /**
     * Сохраняет файл и возвращает его ключ.
     *
     * @param directory        логический раздел: строчные латинские буквы, цифры, {@code -} и {@code /}
     * @param originalFileName имя файла от клиента; путь в нём, если есть, отбрасывается
     * @param size             размер содержимого в байтах
     * @throws IllegalArgumentException если имя файла пустое или раздел некорректен
     * @throws FileStorageException     если хранилище недоступно
     */
    String store(String directory, String originalFileName, InputStream content, long size);

    /**
     * Открывает файл на чтение. Ресурс одноразовый: поток можно получить один раз.
     *
     * @throws StoredFileNotFoundException если файла с таким ключом нет
     * @throws FileStorageException        если хранилище недоступно
     */
    Resource load(String key);

    /**
     * Удаляет файл, если он есть. Сбой хранилища только логируется: осиротевший файл
     * безопаснее, чем откат пользовательской операции из-за недоступного хранилища.
     */
    void delete(String key);
}
