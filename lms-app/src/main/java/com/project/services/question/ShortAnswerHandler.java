package com.project.services.question;

import com.project.models.enums.QuestionType;
import com.project.models.question.ShortAnswerContent;
import com.project.models.question.TextAnswer;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Короткий ответ: полный балл при совпадении с любым из допустимых.
 * <p>
 * Лишние пробелы и разница между «е» и «ё» не учитываются.
 */
@Component
class ShortAnswerHandler implements QuestionTypeHandler<ShortAnswerContent, TextAnswer> {

    @Override
    public QuestionType type() {
        return QuestionType.SHORT_ANSWER;
    }

    @Override
    public Class<TextAnswer> answerClass() {
        return TextAnswer.class;
    }

    @Override
    public List<String> validate(ShortAnswerContent content) {
        if (content.acceptedAnswers().isEmpty()) {
            return List.of("Укажите хотя бы один допустимый ответ.");
        }
        return List.of();
    }

    @Override
    public float grade(ShortAnswerContent content, TextAnswer answer, int maxPoints) {
        String given = normalize(answer.text(), content.caseSensitive());
        boolean correct = content.acceptedAnswers().stream()
                .anyMatch(accepted -> normalize(accepted, content.caseSensitive()).equals(given));
        return correct ? maxPoints : 0f;
    }

    private static String normalize(String text, boolean caseSensitive) {
        String result = Normalizer.normalize(text, Normalizer.Form.NFKC)
                .replaceAll("\\s+", " ")
                .strip()
                .replace('ё', 'е')
                .replace('Ё', 'Е');
        return caseSensitive ? result : result.toLowerCase(Locale.ROOT);
    }
}
