package com.project.storage;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Выбирает адаптер {@link FileStorage} по {@code lms.storage.type} (по умолчанию {@code s3}).
 */
@AutoConfiguration
@EnableConfigurationProperties(FileStorageProperties.class)
public class FileStorageAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(name = "lms.storage.type", havingValue = "local")
    FileStorage localFileStorage(FileStorageProperties properties) {
        return new LocalFileStorage(properties.local().root());
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "lms.storage.type", havingValue = "s3", matchIfMissing = true)
    static class S3StorageConfiguration {

        /**
         * Клиент под S3-совместимые хранилища: path-style адресация бакетов, контрольные суммы
         * только там, где их требует протокол (новые CRC-заголовки SDK понимает не каждое хранилище).
         */
        @Bean(destroyMethod = "close")
        @ConditionalOnMissingBean
        S3Client storageS3Client(FileStorageProperties properties) {
            FileStorageProperties.S3 s3 = properties.s3();
            return S3Client.builder()
                    .endpointOverride(s3.endpoint())
                    .region(Region.of(s3.region()))
                    .credentialsProvider(StaticCredentialsProvider.create(
                            AwsBasicCredentials.create(s3.accessKey(), s3.secretKey())))
                    .forcePathStyle(true)
                    .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                    .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                    .build();
        }

        @Bean
        @ConditionalOnMissingBean
        FileStorage s3FileStorage(S3Client storageS3Client, FileStorageProperties properties) {
            return new S3FileStorage(storageS3Client, properties.s3().bucket());
        }
    }
}
