package com.project.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class FileNamesTest {

    @ParameterizedTest
    @ValueSource(strings = {"Отчёт №1 (итог).docx", "report..v2.pdf", ".gitignore", "a'b & c%20+;=.txt", "отчёт 😀.pdf"})
    void ordinaryNamesAreKept(String name) {
        assertThat(FileNames.clean(name)).isEqualTo(name);
    }

    @ParameterizedTest
    @CsvSource({
            "C:\\Users\\me\\report.pdf, report.pdf",
            "../../../evil.txt, evil.txt",
            "Лаба 1: <черновик>?.docx, Лаба 1_ _черновик__.docx",
            "a|b*c.txt, a_b_c.txt",
            "report.pdf. . , report.pdf"})
    void pathsAndForbiddenCharactersAreRemoved(String name, String expected) {
        assertThat(FileNames.clean(name)).isEqualTo(expected);
    }

    @Test
    void invisibleCharactersAreRemoved() {
        assertThat(FileNames.clean("a\r\nb\0c\t.txt")).isEqualTo("abc.txt");
        assertThat(FileNames.clean("report\u202Excod.exe")).as("смена направления текста").isEqualTo("reportxcod.exe");
        assertThat(FileNames.clean("a\uD83D.txt")).as("половина эмодзи").isEqualTo("a_.txt");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "..", "dir/", "dir/..", "...", "\u200B"})
    void emptyNameIsReplaced(String name) {
        assertThat(FileNames.clean(name)).isEqualTo("file");
    }

    @Test
    void longNameIsShortenedButKeepsExtension() {
        assertThat(FileNames.clean("я".repeat(300) + ".docx")).isEqualTo("я".repeat(250) + ".docx");
        assertThat(FileNames.clean("a." + "b".repeat(300))).hasSize(255);
    }

    @ParameterizedTest
    @ValueSource(strings = {"я", "a", "😀", "漢"})
    void shorteningByBytesDoesNotBreakCharacters(String letter) {
        String name = FileNames.clean(letter.repeat(120) + letter.repeat(80) + ".docx", 180);

        assertThat(name).endsWith(letter + ".docx").doesNotContain("?");
        assertThat(name.getBytes(StandardCharsets.UTF_8).length).isBetween(176, 180);
        assertThat(name.replace(letter, "")).isEqualTo(".docx");
    }
}
