package com.project.storage;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class FileStorageAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(FileStorageAutoConfiguration.class));

    @Test
    void s3AdapterIsTheDefault() {
        contextRunner
                .withPropertyValues(
                        "lms.storage.s3.endpoint=http://localhost:8333",
                        "lms.storage.s3.access-key=key",
                        "lms.storage.s3.secret-key=secret")
                .run(context -> assertThat(context).getBean(FileStorage.class).isInstanceOf(S3FileStorage.class));
    }

    @Test
    void localAdapterIsSelectedByProperty() {
        contextRunner
                .withPropertyValues("lms.storage.type=local")
                .run(context -> assertThat(context).getBean(FileStorage.class).isInstanceOf(LocalFileStorage.class));
    }
}
