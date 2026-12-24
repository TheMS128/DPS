package com.project.services.question;

import com.project.models.question.GapFillContent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Запись текста с пропусками в форме преподавателя: {@code Протокол [[TCP|ТСП]] надёжен}.
 */
final class GapText {

    static final String OPENING = "[[";

    private static final String CLOSING = "]]";

    private GapText() {
    }

    /**
     * Разбирает текст за один проход. Если пропуск не закрыт на своей строке, остаток вместе со скобками
     * попадает в последний фрагмент, и проверка вопроса сообщит об ошибке.
     */
    static GapFillContent parse(String text, boolean caseSensitive, boolean forgiveTypos, boolean partialCredit) {
        String source = text == null ? "" : text.replace("\r\n", "\n").strip();
        List<String> fragments = new ArrayList<>();
        List<List<String>> gaps = new ArrayList<>();
        int end = 0;
        int opening = source.indexOf(OPENING);
        while (opening >= 0) {
            int start = opening + OPENING.length();
            int closing = findClosing(source, start);
            String answers = closing < 0 ? OPENING : source.substring(start, closing);
            if (answers.contains(OPENING) || answers.contains("\n")) {
                break;
            }
            fragments.add(source.substring(end, opening));
            gaps.add(Arrays.stream(answers.split("\\|"))
                    .map(String::strip)
                    .filter(answer -> !answer.isEmpty())
                    .toList());
            end = closing + CLOSING.length();
            opening = source.indexOf(OPENING, end);
        }
        fragments.add(source.substring(end));
        return new GapFillContent(fragments, gaps, caseSensitive, forgiveTypos, partialCredit);
    }

    /**
     * Последняя из подряд идущих скобок закрывает пропуск, поэтому ответ может быть вида a[0].
     */
    private static int findClosing(String source, int start) {
        int closing = source.indexOf(CLOSING, start);
        while (closing >= 0 && source.startsWith("]", closing + CLOSING.length())) {
            closing++;
        }
        return closing;
    }

    static String format(GapFillContent content) {
        StringBuilder text = new StringBuilder(content.fragments().getFirst());
        for (int i = 0; i < content.gaps().size(); i++) {
            text.append(OPENING).append(String.join("|", content.gaps().get(i))).append(CLOSING)
                    .append(content.fragments().get(i + 1));
        }
        return text.toString();
    }
}
