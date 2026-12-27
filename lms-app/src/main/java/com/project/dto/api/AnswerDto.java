package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Ответ студента на вопрос попытки. Заполнено поле, которое подходит виду вопроса, остальные пустые.
 *
 * @param answerId          идентификатор вопроса в попытке
 * @param selectedOptionIds выбранные варианты (SINGLE, MULTIPLE) или все элементы в порядке студента (ORDERING)
 * @param text              ответ текстом, числом или как true / false
 * @param pairs             составленные пары (MATCHING): id элемента → id варианта
 * @param gaps              заполненные пропуски по порядку (GAP_FILL)
 */
public record AnswerDto(Long answerId,
        List<String> selectedOptionIds,
        @Nullable String text,
        Map<String, String> pairs,
        List<String> gaps) {

    /**
     * Отсутствующие списки считает пустыми. Запрос с null внутри списка будет отклонён.
     */
    public AnswerDto {
        selectedOptionIds = List.copyOf(Objects.requireNonNullElse(selectedOptionIds, List.of()));
        pairs = Map.copyOf(Objects.requireNonNullElse(pairs, Map.of()));
        gaps = List.copyOf(Objects.requireNonNullElse(gaps, List.of()));
    }
}
