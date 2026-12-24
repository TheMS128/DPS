package com.project.dto.course.tests;

import com.project.models.enums.QuestionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.util.ArrayList;
import java.util.List;
import static com.project.models.enums.QuestionType.SINGLE;

/**
 * Полный DTO вопроса для административного управления.
 * <p>
 * Содержит исчерпывающую информацию о вопросе, включая настройки баллов,
 * эталонные ответы и список вариантов для закрытых типов вопросов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class QuestionDto {

    /**
     * Идентификатор вопроса.
     */
    private Long id;

    /**
     * Идентификатор теста, к которому привязан вопрос.
     */
    private Long testId;

    /**
     * Идентификатор предмета для контроля прав доступа.
     */
    private Long subjectId;

    /**
     * Формулировка вопроса.
     */
    @NotBlank(message = "Текст вопроса обязателен")
    private String text;

    /**
     * Тип вопроса (одиночный выбор, множественный, открытый).
     */
    private QuestionType type = SINGLE;

    /**
     * Эталонный текстовый ответ (используется для типа OPEN).
     */
    private String referenceAnswer;

    /**
     * Количество баллов, начисляемых за правильный ответ.
     */
    @Min(value = 1, message = "Баллы должны быть от 1")
    @Max(value = 100, message = "Баллы должны быть до 100")
    private int points = 1;

    /**
     * Список вариантов ответа для вопросов с выбором.
     */
    private List<AnswerOptionDto> answers = new ArrayList<>();

    /**
     * Начислять ли часть баллов за неполный ответ (для MULTIPLE, MATCHING, ORDERING и GAP_FILL).
     */
    private boolean partialCredit;

    /**
     * Верно ли утверждение (для TRUE_FALSE).
     */
    private boolean correctAnswer = true;

    /**
     * Допустимые ответы, каждый с новой строки (для SHORT_ANSWER).
     */
    private String acceptedAnswers;

    /**
     * Учитывать ли регистр букв (для SHORT_ANSWER и GAP_FILL).
     */
    private boolean caseSensitive;

    /**
     * Прощать опечатки (для SHORT_ANSWER и GAP_FILL).
     */
    private boolean forgiveTypos;

    /**
     * Верное число (для NUMERIC). Строка, чтобы принимать запятую и вернуть в форму введённое с ошибкой.
     */
    private String numericValue;

    /**
     * Допустимое отклонение (для NUMERIC); пустое значение — 0.
     */
    private String numericTolerance;

    /**
     * Пары (для MATCHING).
     */
    private List<MatchingPairDto> pairs = new ArrayList<>();

    /**
     * Элементы в верном порядке, каждый с новой строки (для ORDERING).
     */
    private String orderedItems;

    /**
     * Текст с пропусками вида [[ответ|другой ответ]] (для GAP_FILL).
     */
    private String gapText;
}
