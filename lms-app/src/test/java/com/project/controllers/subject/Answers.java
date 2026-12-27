package com.project.controllers.subject;

import com.project.dto.api.AnswerDto;
import com.project.dto.api.AnswersDto;
import com.project.dto.api.AttemptDto;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Ответы студента для запросов к API; вопрос задаётся номером в попытке.
 */
final class Answers {

    private static final JsonMapper JSON = JsonMapper.shared();

    private Answers() {
    }

    static AnswerDto choice(AttemptDto attempt, int question, String... optionIds) {
        return new AnswerDto(id(attempt, question), List.of(optionIds), null, null, null);
    }

    static AnswerDto text(AttemptDto attempt, int question, String text) {
        return new AnswerDto(id(attempt, question), null, text, null, null);
    }

    static AnswerDto pairs(AttemptDto attempt, int question, Map<String, String> pairs) {
        return new AnswerDto(id(attempt, question), null, null, pairs, null);
    }

    static AnswerDto gaps(AttemptDto attempt, int question, String... values) {
        return new AnswerDto(id(attempt, question), null, null, null, List.of(values));
    }

    static String json(AnswerDto... answers) {
        return JSON.writeValueAsString(new AnswersDto(List.of(answers)));
    }

    static <T> T read(MvcResult result, Class<T> type) throws Exception {
        return JSON.readValue(result.getResponse().getContentAsString(StandardCharsets.UTF_8), type);
    }

    private static Long id(AttemptDto attempt, int question) {
        return attempt.questions().get(question).answerId();
    }
}
