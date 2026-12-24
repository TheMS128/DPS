package com.project.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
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
