package com.project.dto.api;

import java.util.List;

/**
 * Ответы, которые нужно записать в попытку. Вопросы, которых здесь нет, не меняются.
 */
public record AnswersDto(List<AnswerDto> answers) {

    public AnswersDto {
        answers = List.copyOf(answers);
    }
}
