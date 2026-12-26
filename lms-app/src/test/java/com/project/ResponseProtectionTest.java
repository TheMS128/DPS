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
 * Коды отказов и заголовки ответа на настоящем Tomcat: MockMvc не выполняет переход на страницу ошибки.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ResponseProtectionTest {

    @Value("${local.server.port}")
    private int port;

    @Test
    void rejectedPostGetsForbiddenPage() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("username=a&password=b")));

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.body()).contains("Доступ запрещен (403)");
    }

    @Test
    void errorPageIsShownInsteadOfStandardOne() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/js/missing.js")).header("Accept", "text/html"));

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("Страница не найдена (404)");
    }

    @Test
    void inlineScriptsAreForbiddenAndCookieIsNotSentFromOtherSites() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/login")));

        assertThat(response.headers().firstValue("Content-Security-Policy").orElseThrow())
                .contains("default-src 'self'").contains("frame-ancestors 'none'").doesNotContain("script-src");
        assertThat(response.headers().firstValue("Set-Cookie").orElseThrow()).contains("HttpOnly").contains("SameSite=Lax");
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
