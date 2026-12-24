package com.project.services.question;

import com.project.dto.course.tests.AnswerOptionDto;
import com.project.dto.course.tests.AnswerOptionTakeDto;
import com.project.dto.course.tests.QuestionDto;
import com.project.dto.course.tests.QuestionTakeDto;
import com.project.dto.course.tests.UserAnswerInputDto;
import com.project.models.question.AnswerContent;
import com.project.models.question.ChoiceAnswer;
import com.project.models.question.ChoiceOption;
import com.project.models.question.MultipleChoiceContent;
import com.project.models.question.NumericContent;
import com.project.models.question.OpenContent;
import com.project.models.question.QuestionContent;
import com.project.models.question.ShortAnswerContent;
import com.project.models.question.SingleChoiceContent;
import com.project.models.question.TextAnswer;
import com.project.models.question.TrueFalseAnswer;
import com.project.models.question.TrueFalseContent;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Переводит содержимое вопросов и ответы между веб-формами и моделью.
 * <p>
 * Перебор видов в {@code switch} полный: при добавлении нового вида код не скомпилируется,
 * пока вид не обработан здесь.
 */
@Component
public class QuestionFormMapper {

    /**
     * Собирает содержимое вопроса из формы преподавателя.
     */
    public QuestionContent toContent(QuestionDto form) {
        return switch (form.getType()) {
            case SINGLE -> new SingleChoiceContent(toOptions(form.getAnswers()));
            case MULTIPLE -> new MultipleChoiceContent(toOptions(form.getAnswers()), form.isPartialCredit());
            case TRUE_FALSE -> new TrueFalseContent(form.isCorrectAnswer());
            case SHORT_ANSWER -> new ShortAnswerContent(toLines(form.getAcceptedAnswers()), form.isCaseSensitive());
            case NUMERIC -> new NumericContent(Numbers.parse(form.getNumericValue()), toTolerance(form.getNumericTolerance()));
            case OPEN -> new OpenContent(form.getReferenceAnswer());
        };
    }

    /**
     * Заполняет форму преподавателя содержимым вопроса.
     */
    public void fillForm(QuestionDto form, QuestionContent content) {
        form.setType(content.type());
        switch (content) {
            case SingleChoiceContent single -> form.setAnswers(toOptionForms(single.options()));
            case MultipleChoiceContent multiple -> {
                form.setAnswers(toOptionForms(multiple.options()));
                form.setPartialCredit(multiple.partialCredit());
            }
            case TrueFalseContent trueFalse -> form.setCorrectAnswer(trueFalse.correctAnswer());
            case ShortAnswerContent shortAnswer -> {
                form.setAcceptedAnswers(String.join("\n", shortAnswer.acceptedAnswers()));
                form.setCaseSensitive(shortAnswer.caseSensitive());
            }
            case NumericContent numeric -> {
                form.setNumericValue(toText(numeric.value()));
                form.setNumericTolerance(toText(numeric.tolerance()));
            }
            case OpenContent open -> form.setReferenceAnswer(open.referenceAnswer());
        }
    }

    /**
     * Заполняет вопрос для студента. Верные ответы и эталон сюда не попадают.
     */
    public void fillTakeForm(QuestionTakeDto form, QuestionContent content) {
        form.setType(content.type());
        switch (content) {
            case SingleChoiceContent single -> form.setOptions(toTakeOptions(single.options()));
            case MultipleChoiceContent multiple -> form.setOptions(toTakeOptions(multiple.options()));
            case TrueFalseContent _, ShortAnswerContent _, NumericContent _, OpenContent _ -> form.setOptions(List.of());
        }
    }

    /**
     * Извлекает ответ студента из формы.
     *
     * @return ответ или {@code null}, если студент ничего не ввёл
     */
    public AnswerContent toAnswer(QuestionContent content, UserAnswerInputDto input) {
        return switch (content) {
            case SingleChoiceContent _, MultipleChoiceContent _ -> {
                List<String> ids = input.getSelectedOptionIds();
                yield ids == null || ids.isEmpty() ? null : new ChoiceAnswer(List.copyOf(ids));
            }
            case TrueFalseContent _ -> switch (input.getTextAnswer()) {
                case "true" -> new TrueFalseAnswer(true);
                case "false" -> new TrueFalseAnswer(false);
                case null, default -> null;
            };
            case ShortAnswerContent _, NumericContent _, OpenContent _ -> {
                String text = input.getTextAnswer();
                yield text == null || text.isBlank() ? null : new TextAnswer(text);
            }
        };
    }

    private List<String> toLines(String text) {
        return text == null ? List.of() : text.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
    }

    private BigDecimal toTolerance(String text) {
        return text == null || text.isBlank() ? BigDecimal.ZERO : Numbers.parse(text);
    }

    private String toText(BigDecimal number) {
        return number.toPlainString().replace('.', ',');
    }

    private List<ChoiceOption> toOptions(List<AnswerOptionDto> forms) {
        return forms.stream().map(form -> ChoiceOption.of(form.getText(), form.isCorrect())).toList();
    }

    private List<AnswerOptionDto> toOptionForms(List<ChoiceOption> options) {
        List<AnswerOptionDto> forms = new ArrayList<>();
        for (ChoiceOption option : options) {
            AnswerOptionDto form = new AnswerOptionDto();
            form.setText(option.text());
            form.setCorrect(option.correct());
            forms.add(form);
        }
        return forms;
    }

    private List<AnswerOptionTakeDto> toTakeOptions(List<ChoiceOption> options) {
        return options.stream().map(option -> {
            AnswerOptionTakeDto form = new AnswerOptionTakeDto();
            form.setId(option.id());
            form.setText(option.text());
            return form;
        }).toList();
    }
}
