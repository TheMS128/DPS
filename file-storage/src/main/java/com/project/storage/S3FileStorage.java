package com.project.storage;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.Resource;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.io.InputStream;

/**
 * Хранение в S3-совместимом объектном хранилище (в разработке — SeaweedFS).
 */
@Slf4j
@RequiredArgsConstructor
final class S3FileStorage implements FileStorage {

    private final S3Client s3;
    private final String bucket;

    @Override
    public String store(String directory, String originalFileName, InputStream content, long size) {
        String key = StorageKeys.newKey(directory, originalFileName);
        try {
            s3.putObject(request -> request.bucket(bucket).key(key), RequestBody.fromInputStream(content, size));
        } catch (SdkException e) {
            throw new FileStorageException("Не удалось сохранить файл " + key, e);
        }
        return key;
    }

    @Override
    public Resource load(String key) {
        String normalized = StorageKeys.normalize(key);
        try {
            return new ObjectResource(normalized, s3.getObject(request -> request.bucket(bucket).key(normalized)));
        } catch (NoSuchKeyException e) {
            throw new StoredFileNotFoundException(key);
        } catch (SdkException e) {
            throw new FileStorageException("Не удалось прочитать файл " + key, e);
        }
    }

    @Override
    public void delete(String key) {
        String normalized = StorageKeys.normalize(key);
        try {
            s3.deleteObject(request -> request.bucket(bucket).key(normalized));
        } catch (SdkException e) {
            log.warn("Failed to delete stored file {}", key, e);
        }
    }

    /**
     * Уже открытый поток объекта. Размер берётся из ответа S3, чтобы Spring выставил
     * Content-Length, не вычитывая поток заранее.
     */
    private static final class ObjectResource extends AbstractResource {

        private final String key;
        private final ResponseInputStream<GetObjectResponse> stream;
        private boolean consumed;

        ObjectResource(String key, ResponseInputStream<GetObjectResponse> stream) {
            this.key = key;
            this.stream = stream;
        }

        @Override
        public InputStream getInputStream() {
            if (consumed) {
                throw new IllegalStateException("Поток объекта уже прочитан: " + key);
            }
            consumed = true;
            return stream;
        }

        @Override
        public long contentLength() {
            Long length = stream.response().contentLength();
            return length != null ? length : -1;
        }

        @Override
        public boolean exists() {
            return true;
        }

        @Override
        public boolean isOpen() {
            return true;
        }

        @Override
        public String getDescription() {
            return "S3 object [" + key + "]";
        }
    }
}
