package com.project.services.question;

import com.project.models.question.GapFillContent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Запись текста с пропусками в форме преподавателя: {@code Протокол [[TCP|ТСП]] надёжен}.
 */
final class GapText {

    static final String OPENING = "[[";

    // Последняя из подряд идущих скобок закрывает пропуск, поэтому ответ может быть вида a[0].
    private static final Pattern GAP = Pattern.compile("\\[\\[(.*?)]](?!])");

    private GapText() {
    }

    static GapFillContent parse(String text, boolean caseSensitive, boolean forgiveTypos, boolean partialCredit) {
        String source = text == null ? "" : text.replace("\r\n", "\n").strip();
        List<String> fragments = new ArrayList<>();
        List<List<String>> gaps = new ArrayList<>();
        Matcher matcher = GAP.matcher(source);
        int end = 0;
        while (matcher.find()) {
            fragments.add(source.substring(end, matcher.start()));
            gaps.add(Arrays.stream(matcher.group(1).split("\\|"))
                    .map(String::strip)
                    .filter(answer -> !answer.isEmpty())
                    .toList());
            end = matcher.end();
        }
        fragments.add(source.substring(end));
        return new GapFillContent(fragments, gaps, caseSensitive, forgiveTypos, partialCredit);
    }

    static String format(GapFillContent content) {
        StringBuilder text = new StringBuilder(content.fragments().getFirst());
        for (int i = 0; i < content.gaps().size(); i++) {
            text.append(OPENING).append(String.join("|", content.gaps().get(i))).append("]]")
                    .append(content.fragments().get(i + 1));
        }
        return text.toString();
    }
}
