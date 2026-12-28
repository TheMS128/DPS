package com.project.aireview.model;

import com.project.aireview.ReviewFailedException;
import com.project.aireview.ServiceUnavailableException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Обмен с Ollama на поддельном сервере.
 */
class OllamaModelTest {

    private final JsonMapper json = new JsonMapper();
    private final CountDownLatch stopped = new CountDownLatch(1);
    private HttpServer server;
    private OllamaModel model;
    private String request;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        model = new OllamaModel(new ModelProperties(URI.create("http://localhost:" + server.getAddress().getPort()),
                "gpt:1", 65536, 12000, Duration.ofSeconds(1)), json);
    }

    @AfterEach
    void stopServer() {
        stopped.countDown();
        server.stop(0);
    }

    @Test
    void joinsStreamedAnswer() {
        answer(200, """
                {"message":{"thinking":"думаю"}}
                {"message":{"content":"{\\"a\\":"}}
                {"message":{"content":"1}"},"done":true,"done_reason":"stop","prompt_eval_count":10,"eval_count":5}
                """);

        assertThat(ask()).isEqualTo(new LanguageModel.Reply("{\"a\":1}", 10, 5));
        JsonNode sent = json.readTree(request);
        assertThat(sent.at("/options/num_ctx").asInt()).isEqualTo(65536);
        assertThat(sent.at("/messages/0/role").asString()).isEqualTo("system");
        assertThat(sent.at("/messages/1/content").asString()).isEqualTo("данные");
    }

    @Test
    void unfinishedAnswerIsRetried() {
        for (String body : new String[]{"{\"message\":{\"content\":\"{\"}}", "{\"message\"", "{\"error\":\"parse\"}",
                "{\"done\":true,\"done_reason\":\"length\"}"}) {
            answer(200, body);
            assertThat(catchThrowableOfType(ReviewFailedException.class, this::ask).isPermanent()).as(body).isFalse();
        }
    }

    @Test
    void tooLongWorkIsNotRetried() {
        answer(400, "{\"error\":\"input length exceeds the context length\"}");

        assertThat(catchThrowableOfType(ReviewFailedException.class, this::ask).isPermanent()).isTrue();
    }

    @Test
    void missingModelOrServerIsUnavailable() {
        answer(404, "{\"error\":\"model not found\"}");
        assertThatThrownBy(this::ask).isInstanceOf(ServiceUnavailableException.class);

        server.stop(0);
        assertThatThrownBy(this::ask).isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void hangingAnswerIsAbandoned() {
        server.createContext("/api/chat", exchange -> {
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write("{}\n".getBytes(UTF_8));
            exchange.getResponseBody().flush();
            try {
                stopped.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        assertThatThrownBy(this::ask).isInstanceOf(ReviewFailedException.class).hasMessageContaining("вовремя");
    }

    @Test
    void digestBelongsToConfiguredModel() {
        answer("/api/tags", 200, "{\"models\":[{\"name\":\"other\",\"digest\":\"x\"},{\"name\":\"gpt:1\",\"digest\":\"y\"}]}");
        assertThat(model.digest()).isEqualTo("y");

        answer("/api/tags", 200, "{\"models\":[]}");
        assertThatThrownBy(model::digest).isInstanceOf(ServiceUnavailableException.class);
    }

    private LanguageModel.Reply ask() {
        return model.ask("правила", "данные", json.createObjectNode());
    }

    private void answer(int status, String body) {
        answer("/api/chat", status, body);
    }

    private void answer(String path, int status, String body) {
        try {
            server.removeContext(path);
        } catch (IllegalArgumentException _) {
            // Первый ответ: заменять ещё нечего.
        }
        server.createContext(path, exchange -> {
            request = new String(exchange.getRequestBody().readAllBytes(), UTF_8);
            byte[] bytes = body.getBytes(UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }
}
