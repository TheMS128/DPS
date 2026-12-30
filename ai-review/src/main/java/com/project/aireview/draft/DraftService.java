package com.project.aireview.draft;

import com.project.aireview.ReviewFailedException;
import com.project.aireview.content.Work;
import com.project.aireview.content.WorkReader;
import com.project.aireview.model.LanguageModel;
import com.project.aireview.model.LanguageModel.Reply;
import com.project.aireview.model.ModelProperties;
import com.project.review.ReviewDraft;
import com.project.review.ReviewDraft.Origin;
import com.project.review.ReviewTask;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Готовит черновик в два прохода: проверка по требованиям, затем самопроверка найденных замечаний.
 * <p>
 * Работа студента — только данные. Она приходит модели отдельным сообщением между метками со случайной строкой,
 * которую студент знать не может, и никогда не попадает в инструкции.
 */
@Slf4j
@Service
public class DraftService {

    /** Меняется вместе с файлами в {@code prompts/}: по ней видно, какими правилами получен черновик. */
    static final String RULES_VERSION = "1";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([A-Z]+)}}");

    private static final SecureRandom RANDOM = new SecureRandom();

    private final WorkReader workReader;
    private final LanguageModel model;
    private final ModelProperties properties;
    private final JsonMapper json;

    private final String rules = prompt("rules.md");
    private final String reviewPrompt = prompt("review.md");
    private final String selfcheckPrompt = prompt("selfcheck.md");
    private final JsonNode reviewSchema;
    private final JsonNode selfcheckSchema;

    public DraftService(WorkReader workReader, LanguageModel model, ModelProperties properties, JsonMapper json) {
        this.workReader = workReader;
        this.model = model;
        this.properties = properties;
        this.json = json.rebuild().propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build();
        this.reviewSchema = json.readTree(prompt("review.schema.json"));
        this.selfcheckSchema = json.readTree(prompt("selfcheck.schema.json"));
    }

    public ReviewDraft prepare(ReviewTask task) {
        long started = System.nanoTime();
        Work work = workReader.read(task.files());
        String digest = model.digest();
        String boundary = newBoundary();
        String report = block("REPORT", boundary, work.text());

        Reply review = model.ask(instructions(reviewPrompt, task, boundary, reviewSchema), report, reviewSchema);
        ReviewAnswer answer = parse(review.content(), ReviewAnswer.class);
        Reply selfcheck = answer.errors().isEmpty() ? new Reply("{}", 0, 0)
                : model.ask(instructions(selfcheckPrompt, task, boundary, selfcheckSchema),
                        // В замечаниях есть цитаты из работы, поэтому и они — данные.
                        block("REMARKS", boundary, numbered(answer.errors())) + "\n\n" + report, selfcheckSchema);

        Origin origin = new Origin(properties.name(), digest, RULES_VERSION,
                review.inputTokens() + selfcheck.inputTokens(), review.outputTokens() + selfcheck.outputTokens(),
                Duration.ofNanos(System.nanoTime() - started).toSeconds());
        return new DraftAssembler(task.requirements(), work)
                .assemble(answer, parse(selfcheck.content(), SelfcheckAnswer.class), origin);
    }

    private String instructions(String template, ReviewTask task, String boundary, JsonNode schema) {
        Map<String, String> values = Map.of(
                "RULES", rules,
                "TITLE", task.title(),
                "TASK", task.description().isBlank() ? "Текст задания не приложен, ориентируйся на требования." : task.description(),
                "REQUIREMENTS", json.writerWithDefaultPrettyPrinter().writeValueAsString(task.requirements()),
                "SCHEMA", schema.toString(),
                "BOUNDARY", boundary);
        // Замена за один проход: подставленный текст сам шаблоном не считается.
        StringBuilder result = new StringBuilder();
        Matcher matcher = PLACEHOLDER.matcher(template);
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(values.get(matcher.group(1))));
        }
        return matcher.appendTail(result).toString();
    }

    private String numbered(List<ReviewAnswer.Remark> remarks) {
        return json.writerWithDefaultPrettyPrinter().writeValueAsString(IntStream.range(0, remarks.size())
                .mapToObj(index -> Map.of("index", index, "remark", remarks.get(index)))
                .toList());
    }

    private <T> T parse(String content, Class<T> type) {
        T answer = null;
        try {
            answer = json.readValue(content, type);
        } catch (JacksonException e) {
            log.warn("Model answer is not valid JSON: {}", e.getOriginalMessage());
        }
        if (answer == null) {
            throw ReviewFailedException.retryable("Модель ответила не по схеме.");
        }
        return answer;
    }

    private static String block(String name, String boundary, String content) {
        return "<<<" + name + " boundary=" + boundary + ">>>\n" + content + "\n<<<END boundary=" + boundary + ">>>";
    }

    private static String newBoundary() {
        byte[] bytes = new byte[9];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String prompt(String name) {
        try {
            return new ClassPathResource("prompts/" + name).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
