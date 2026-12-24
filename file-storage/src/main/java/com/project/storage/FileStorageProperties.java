package com.project.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.net.URI;
import java.nio.file.Path;

/**
 * Настройки хранилища ({@code lms.storage.*}).
 *
 * @param type  какой адаптер использовать
 * @param local настройки для {@link Type#LOCAL}
 * @param s3    настройки для {@link Type#S3}
 */
@ConfigurationProperties("lms.storage")
record FileStorageProperties(
        @DefaultValue("s3") Type type,
        @DefaultValue Local local,
        @DefaultValue S3 s3) {

    enum Type { LOCAL, S3 }

    /**
     * @param root корневой каталог; относительный путь считается от рабочего каталога процесса
     */
    record Local(@DefaultValue("uploads") Path root) {
    }

    /**
     * @param endpoint  адрес S3 API, например {@code http://localhost:8333} для SeaweedFS
     * @param region    регион; SeaweedFS его игнорирует, но SDK требует
     * @param bucket    бакет, в котором лежат все файлы приложения
     * @param accessKey ключ доступа
     * @param secretKey секретный ключ
     */
    record S3(
            URI endpoint,
            @DefaultValue("us-east-1") String region,
            @DefaultValue("lms") String bucket,
            String accessKey,
            String secretKey) {
    }
}
