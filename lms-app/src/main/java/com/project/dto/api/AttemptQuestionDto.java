package com.project.dto.api;

import com.project.models.enums.QuestionType;

import java.util.List;

/**
 * Вопрос попытки в том виде, в котором его видит студент: без верных ответов и эталона.
 *
 * @param answerId  идентификатор вопроса в попытке
 * @param options   варианты ответа; для ORDERING — элементы в порядке, который сейчас выбран
 * @param items     элементы слева, которым нужно выбрать вариант (MATCHING)
 * @param fragments текст между пропусками (GAP_FILL): после каждого фрагмента, кроме последнего, идёт пропуск
 * @param saved     ответ, сохранённый по ходу попытки
 */
public record AttemptQuestionDto(Long answerId,
        String text,
        QuestionType type,
        int points,
        List<OptionDto> options,
        List<OptionDto> items,
        List<String> fragments,
        AnswerDto saved) {
}
