package com.project.dto.course.tests;

import com.project.models.enums.QuestionType;
import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO вопроса, адаптированный для отображения в интерфейсе тестирования.
 * <p>
 * Передает студенту только необходимую для ответа информацию,
 * скрывая внутренние механизмы проверки.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class QuestionTakeDto {

    /**
     * Идентификатор вопроса.
     */
    private Long answerId;

    /**
     * Текст вопроса.
     */
    private String text;

    /**
     * Тип вопроса для выбора корректного UI-компонента (радиокнопки/чекбоксы).
     */
    private QuestionType type;

    /**
     * Потенциальная ценность вопроса в баллах.
     */
    private int points;

    /**
     * Доступные варианты ответов.
     */
    private List<AnswerOptionTakeDto> options = new ArrayList<>();

    /**
     * Элементы слева, которым нужно выбрать вариант (для MATCHING).
     */
    private List<AnswerOptionTakeDto> items = new ArrayList<>();

    /**
     * Текст между пропусками (для GAP_FILL): после каждого фрагмента, кроме последнего, идёт пропуск.
     */
    private List<String> fragments = new ArrayList<>();

    /**
     * Ответ, сохранённый по ходу попытки, в том же виде, в котором его присылает форма.
     */
    private UserAnswerInputDto saved = new UserAnswerInputDto();
}
