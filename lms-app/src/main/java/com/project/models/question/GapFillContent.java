package com.project.models.question;

import com.project.models.enums.QuestionType;

import java.util.List;

/**
 * Текст с пропусками, которые студент заполняет.
 *
 * @param fragments     текст между пропусками; всегда на один фрагмент больше, чем пропусков
 * @param gaps          допустимые ответы для каждого пропуска
 * @param caseSensitive учитывать ли регистр букв
 * @param forgiveTypos  прощать ли опечатки
 * @param partialCredit начислять ли баллы за каждый верный пропуск
 */
public record GapFillContent(List<String> fragments,
        List<List<String>> gaps,
        boolean caseSensitive,
        boolean forgiveTypos,
        boolean partialCredit) implements QuestionContent {

    @Override
    public QuestionType type() {
        return QuestionType.GAP_FILL;
    }
}
