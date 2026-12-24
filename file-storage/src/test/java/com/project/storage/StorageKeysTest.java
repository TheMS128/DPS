package com.project.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class StorageKeysTest {

    @Test
    void newKeyKeepsOnlyFileNameFromClientPath() {
        assertThat(StorageKeys.newKey("labs/submissions", "C:\\Users\\me\\report.pdf"))
                .matches("labs/submissions/[0-9a-f-]{36}_report\\.pdf");
        assertThat(StorageKeys.newKey("lectures", "../../etc/passwd"))
                .matches("lectures/[0-9a-f-]{36}_passwd");
    }

    @Test
    void fileNameWithDotsInsideIsAllowed() {
        assertThat(StorageKeys.fileName("report..v2.pdf")).isEqualTo("report..v2.pdf");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "..", "dir/", "dir/.."})
    void emptyOrDotFileNamesAreRejected(String name) {
        assertThatIllegalArgumentException().isThrownBy(() -> StorageKeys.fileName(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Labs", "labs/", "/labs", "labs/../etc", "labs_x"})
    void invalidDirectoriesAreRejected(String directory) {
        assertThatIllegalArgumentException().isThrownBy(() -> StorageKeys.newKey(directory, "a.pdf"));
    }

    @Test
    void legacyKeyWithLeadingSlashIsNormalized() {
        assertThat(StorageKeys.normalize("/labs/attachments/x_a.pdf")).isEqualTo("labs/attachments/x_a.pdf");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "/", "labs/../../secret", "./a", "labs//a", "labs\\a", "labs/a/"})
    void traversalAndMalformedKeysAreRejected(String key) {
        assertThatIllegalArgumentException().isThrownBy(() -> StorageKeys.normalize(key));
    }
}
