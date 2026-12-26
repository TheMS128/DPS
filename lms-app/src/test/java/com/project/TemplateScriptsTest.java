package com.project;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Content-Security-Policy запрещает код в разметке: такой обработчик молча не сработал бы.
 */
class TemplateScriptsTest {

    private static final Path RESOURCES = Path.of("lms-app/src/main/resources");
    private static final Pattern INLINE_CODE = Pattern.compile(
            "[\\s\"'](th:)?on[a-z]+\\s*=\\s*[\"']|javascript:|<script(?![^>]*src=)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ACTION = Pattern.compile("data-on-[a-z]+=\"(\\w+)\"");
    private static final Pattern SCRIPT = Pattern.compile("@\\{(/js/[\\w-]+\\.js)}");
    private static final Pattern REGISTERED = Pattern.compile("PageActions\\.register\\(\\{(.*)}\\)");

    static Stream<Path> templates() throws IOException {
        try (Stream<Path> files = Files.walk(RESOURCES.resolve("templates"))) {
            return files.filter(file -> file.toString().endsWith(".html")).toList().stream();
        }
    }

    @ParameterizedTest
    @MethodSource("templates")
    void templateHasNoInlineCodeAndKnownActionsOnly(Path template) throws IOException {
        String html = Files.readString(template);

        assertThat(INLINE_CODE.matcher(html).results().map(MatchResult::group)).as("код в разметке").isEmpty();

        StringBuilder registered = new StringBuilder("submitForm");
        for (String script : find(SCRIPT, html)) {
            Path file = RESOURCES.resolve("static" + script);
            assertThat(file).exists();
            find(REGISTERED, Files.readString(file)).forEach(names -> registered.append(", ").append(names));
        }
        Set<String> names = Stream.of(registered.toString().split("\\W+")).collect(Collectors.toSet());
        assertThat(names).containsAll(find(ACTION, html));
    }

    private static List<String> find(Pattern pattern, String text) {
        return pattern.matcher(text).results().map(match -> match.group(1)).toList();
    }
}
