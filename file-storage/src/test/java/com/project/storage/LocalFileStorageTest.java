package com.project.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.Resource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class LocalFileStorageTest {

    @TempDir
    Path root;

    @Test
    void storedFileCanBeLoadedAndDeleted() throws IOException {
        LocalFileStorage storage = new LocalFileStorage(root);
        byte[] content = "лекция".getBytes(StandardCharsets.UTF_8);

        String key = storage.store("lectures", "intro.txt", new ByteArrayInputStream(content), content.length);

        Resource loaded = storage.load(key);
        assertThat(loaded.getContentAsByteArray()).isEqualTo(content);

        storage.delete(key);
        assertThatExceptionOfType(StoredFileNotFoundException.class).isThrownBy(() -> storage.load(key));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Лаба 1: <итог>?.docx", "a\u0000b.txt", "..", "CON"})
    void anyClientNameCanBeStored(String name) throws IOException {
        LocalFileStorage storage = new LocalFileStorage(root);

        String key = storage.store("lectures", name, new ByteArrayInputStream(new byte[]{1}), 1);
        String longKey = storage.store("lectures", name + "я".repeat(300) + ".pdf", new ByteArrayInputStream(new byte[]{1}), 1);

        assertThat(storage.load(key).getContentAsByteArray()).containsExactly(1);
        assertThat(storage.load(longKey).getContentAsByteArray()).containsExactly(1);
    }

    @Test
    void legacyKeyWithLeadingSlashResolvesToSameFile() throws IOException {
        Files.createDirectories(root.resolve("labs/attachments"));
        Files.writeString(root.resolve("labs/attachments/old_task.docx"), "old");

        LocalFileStorage storage = new LocalFileStorage(root);

        assertThat(storage.load("/labs/attachments/old_task.docx").getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo("old");
    }

    @Test
    void keyOutsideRootIsRejected() {
        LocalFileStorage storage = new LocalFileStorage(root);

        assertThatIllegalArgumentException().isThrownBy(() -> storage.load("../outside.txt"));
    }

    @Test
    void deletingMissingFileIsNoOp() {
        new LocalFileStorage(root).delete("lectures/missing.pdf");
    }
}
