package com.project.aireview.model;

import com.project.aireview.ReviewFailedException;
import com.project.aireview.ServiceUnavailableException;
import tools.jackson.databind.JsonNode;

/**
 * Языковая модель, которая отвечает по схеме JSON.
 */
public interface LanguageModel {

    /**
     * @param system инструкции; сюда не должен попадать текст студента
     * @param user   данные
     * @param schema схема ответа
     * @throws ReviewFailedException       если ответ негоден
     * @throws ServiceUnavailableException если модель недоступна
     */
    Reply ask(String system, String user, JsonNode schema);

    /**
     * Отпечаток весов: под одним именем модель могут обновить.
     */
    String digest();

    /**
     * Ответ модели.
     */
    record Reply(String content, long inputTokens, long outputTokens) {
    }
}
