package com.project.aireview.model;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

/**
 * Настройки языковой модели ({@code ai-review.model.*}).
 *
 * @param url             адрес Ollama
 * @param name            имя модели вместе с тегом
 * @param contextTokens   окно модели в токенах
 * @param maxAnswerTokens предел ответа вместе с рассуждением
 * @param timeout         сколько ждать одного ответа
 */
@ConfigurationProperties("ai-review.model")
public record ModelProperties(URI url, String name, int contextTokens, int maxAnswerTokens, Duration timeout) {
}
