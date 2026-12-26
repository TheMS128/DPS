package com.project;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Пределы для частей формы: проверяются на настоящем Tomcat, MockMvc его не применяет.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RequestLimitsTest {

    private static final int TOO_LARGE = 413;

    @Value("${local.server.port}")
    private int port;

    @Test
    void formWithTooManyPartsIsRejected() throws Exception {
        assertThat(postForm(101)).isEqualTo(TOO_LARGE);
    }

    @Test
    void formWithAllowedPartsIsParsed() throws Exception {
        // Дальше запрос отклоняет уже защита от CSRF: токена в нём нет.
        assertThat(postForm(100)).isNotEqualTo(TOO_LARGE);
    }

    @Test
    void longestFileNameIsAccepted() throws Exception {
        assertThat(postForm(filePart("漢".repeat(255)))).isNotEqualTo(TOO_LARGE);
        assertThat(postForm(filePart("a".repeat(3000)))).isEqualTo(TOO_LARGE);
    }

    private static String filePart(String fileName) {
        return "--b\r\nContent-Disposition: form-data; name=\"files\"; filename=\"" + fileName + "\"\r\n\r\n1\r\n";
    }

    private int postForm(int parts) throws Exception {
        return postForm("--b\r\nContent-Disposition: form-data; name=\"p\"\r\n\r\n1\r\n".repeat(parts));
    }

    private int postForm(String parts) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login"))
                .header("Content-Type", "multipart/form-data; boundary=b")
                .POST(HttpRequest.BodyPublishers.ofString(parts + "--b--\r\n"))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        }
    }
}
