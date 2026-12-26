package com.project.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Проверка типа файла по расширению.
 */
class UploadPolicyTest {

    private final UploadPolicy policy = new UploadPolicy(List.of("pdf", "GZ"));

    @ParameterizedTest
    @ValueSource(strings = {"report.pdf", "REPORT.PDF", "Отчёт 1.2.pdf", "logs.tar.gz", "setup.exe.pdf"})
    void allowedExtensionIsAccepted(String name) {
        assertThatCode(() -> policy.check(List.of(file(name)))).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"setup.exe", "report.pdf.exe", "report.pdf.exe. ", "report.\u202Epdf.exe",
        "pdf", "Makefile", "report.", "dir.pdf/run"})
    void otherFilesAreRejected(String name) {
        assertThatThrownBy(() -> policy.check(List.of(file("report.pdf"), file(name))))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    void messageNamesOnlyRejectedFiles() {
        assertThatThrownBy(() -> policy.check(List.of(file("report.pdf"), file("a.exe"), file("b.bat"))))
                .hasMessageContaining("a.exe, b.bat")
                .hasMessageNotContaining("report.pdf");
    }

    @Test
    void emptyFieldIsIgnored() {
        assertThatCode(() -> policy.check(null)).doesNotThrowAnyException();
        assertThatCode(() -> policy.check(List.of(new MockMultipartFile("files", "", null, new byte[0])))).doesNotThrowAnyException();
    }

    @Test
    void acceptListsExtensionsWithDots() {
        assertThat(policy.getAccept()).isEqualTo(".pdf,.gz");
    }

    private static MultipartFile file(String name) {
        return new MockMultipartFile("files", name, null, new byte[]{1});
    }
}
