package com.project.aireview.model;

import com.project.aireview.ReviewFailedException;
import com.project.aireview.ServiceUnavailableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Модель в Ollama. Используется её собственный API: совместимый с OpenAI не позволяет задать размер окна,
 * а с окном по умолчанию Ollama молча отрезала бы начало работы.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class OllamaModel implements LanguageModel {

    private static final Duration SHORT_TIMEOUT = Duration.ofSeconds(10);

    private final ModelProperties properties;
    private final JsonMapper json;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(SHORT_TIMEOUT).build();

    @Override
    public Reply ask(String system, String user, JsonNode schema) {
        Map<String, Object> body = Map.of(
                "model", properties.name(),
                "stream", true,
                "think", "medium",
                "truncate", false,
                "format", schema,
                "options", Map.of("num_ctx", properties.contextTokens(), "num_predict", properties.maxAnswerTokens()),
                "messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));
        HttpRequest request = HttpRequest.newBuilder(properties.url().resolve("/api/chat"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build();
        return readStream(send(request, properties.timeout()));
    }

    @Override
    public String digest() {
        HttpRequest request = HttpRequest.newBuilder(properties.url().resolve("/api/tags")).build();
        for (JsonNode model : json.readTree(send(request, SHORT_TIMEOUT)).path("models")) {
            if (model.path("name").asString("").equals(properties.name())) {
                return model.path("digest").asString("");
            }
        }
        throw new ServiceUnavailableException("Модель проверки не установлена.", null);
    }

    /**
     * Ответ приходит строками JSON по мере создания. Рассуждение модели не сохраняется.
     */
    private Reply readStream(String body) {
        StringBuilder content = new StringBuilder();
        for (String line : body.lines().filter(line -> !line.isBlank()).toList()) {
            JsonNode part = parse(line);
            if (part.has("error")) {
                log.warn("Model failed while answering: {}", part.path("error"));
                throw ReviewFailedException.retryable("Модель не смогла ответить.");
            }
            content.append(part.path("message").path("content").asString(""));
            if (part.path("done").asBoolean(false)) {
                if (part.path("done_reason").asString("").equals("length")) {
                    throw ReviewFailedException.retryable("Ответ модели оказался слишком длинным.");
                }
                return new Reply(content.toString(), part.path("prompt_eval_count").asLong(0), part.path("eval_count").asLong(0));
            }
        }
        throw ReviewFailedException.retryable("Ответ модели оборвался.");
    }

    private JsonNode parse(String line) {
        try {
            return json.readTree(line);
        } catch (JacksonException e) {
            throw ReviewFailedException.retryable("Ответ модели оборвался.");
        }
    }

    /**
     * Срок действует на весь ответ, а не только на его начало. По истечении запрос отменяется, и Ollama прекращает работу.
     */
    private String send(HttpRequest request, Duration timeout) {
        CompletableFuture<HttpResponse<String>> pending = http.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        try {
            HttpResponse<String> response = pending.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (response.statusCode() == 400) {
                log.warn("Model rejected the request: {}", response.body());
                throw ReviewFailedException.permanent("Модель не приняла работу: скорее всего, она слишком большая.");
            }
            if (response.statusCode() != 200) {
                throw new ServiceUnavailableException("Модель проверки недоступна, код " + response.statusCode() + ".", null);
            }
            return response.body();
        } catch (TimeoutException e) {
            throw ReviewFailedException.retryable("Модель не ответила вовремя.");
        } catch (ExecutionException e) {
            throw new ServiceUnavailableException("Модель проверки недоступна.", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException("Сервис проверки остановлен.", e);
        } finally {
            pending.cancel(true);
        }
    }
}
