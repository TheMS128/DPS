package com.project.services.question;

import com.project.dto.api.AnswerDto;
import com.project.dto.api.AttemptQuestionDto;
import com.project.dto.api.OptionDto;
import com.project.dto.api.QuestionFormDto;
import com.project.dto.course.tests.AnswerOptionDto;
import com.project.dto.course.tests.MatchingPairDto;
import com.project.dto.course.tests.QuestionDto;
import com.project.models.StudentAnswer;
import com.project.models.question.AnswerContent;
import com.project.models.question.ChoiceAnswer;
import com.project.models.question.ChoiceOption;
import com.project.models.question.GapFillAnswer;
import com.project.models.question.GapFillContent;
import com.project.models.question.MatchingAnswer;
import com.project.models.question.MatchingContent;
import com.project.models.question.MultipleChoiceContent;
import com.project.models.question.NumericContent;
import com.project.models.question.OpenContent;
import com.project.models.question.OrderingContent;
import com.project.models.question.QuestionContent;
import com.project.models.question.ShortAnswerContent;
import com.project.models.question.SingleChoiceContent;
import com.project.models.question.TextAnswer;
import com.project.models.question.TextItem;
import com.project.models.question.TrueFalseAnswer;
import com.project.models.question.TrueFalseContent;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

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
            case SHORT_ANSWER -> new ShortAnswerContent(
                    toLines(form.getAcceptedAnswers()), form.isCaseSensitive(), form.isForgiveTypos());
            case NUMERIC -> new NumericContent(Numbers.parse(form.getNumericValue()), toTolerance(form.getNumericTolerance()));
            case MATCHING -> toMatching(form);
            case ORDERING -> new OrderingContent(
                    toLines(form.getOrderedItems()).stream().map(TextItem::of).toList(), List.of(), form.isPartialCredit());
            case GAP_FILL -> GapText.parse(
                    form.getGapText(), form.isCaseSensitive(), form.isForgiveTypos(), form.isPartialCredit());
            case OPEN -> new OpenContent(form.getReferenceAnswer());
        };
    }

    /**
     * Переносит поля формы приложения в форму веб-версии: дальше у них общие правила.
     */
    public QuestionDto toWebForm(QuestionFormDto form) {
        QuestionDto dto = new QuestionDto();
        dto.setType(form.type());
        dto.setText(form.text());
        dto.setPoints(form.points());
        dto.setAnswers(form.options().stream().map(option -> {
            AnswerOptionDto answer = new AnswerOptionDto();
            answer.setText(option.text());
            answer.setCorrect(option.correct());
            return answer;
        }).toList());
        dto.setCorrectAnswer(form.correctAnswer());
        dto.setAcceptedAnswers(form.acceptedAnswers());
        dto.setNumericValue(form.numericValue());
        dto.setNumericTolerance(form.numericTolerance());
        dto.setPairs(form.pairs().stream().map(pair -> toPairForm(pair.left(), pair.right())).toList());
        dto.setOrderedItems(form.orderedItems());
        dto.setGapText(form.gapText());
        dto.setReferenceAnswer(form.referenceAnswer());
        dto.setPartialCredit(form.partialCredit());
        dto.setCaseSensitive(form.caseSensitive());
        dto.setForgiveTypos(form.forgiveTypos());
        return dto;
    }

    /**
     * Обратное преобразование: заполненная форма веб-версии для приложения.
     */
    public QuestionFormDto toApiForm(QuestionDto dto) {
        return new QuestionFormDto(dto.getType(), dto.getText(), dto.getPoints(),
                dto.getAnswers().stream()
                        .map(answer -> new QuestionFormDto.OptionFormDto(answer.getText(), answer.isCorrect()))
                        .toList(),
                dto.isCorrectAnswer(), dto.getAcceptedAnswers(), dto.getNumericValue(), dto.getNumericTolerance(),
                dto.getPairs().stream()
                        .map(pair -> new QuestionFormDto.PairFormDto(pair.getLeft(), pair.getRight()))
                        .toList(),
                dto.getOrderedItems(), dto.getGapText(), dto.getReferenceAnswer(),
                dto.isPartialCredit(), dto.isCaseSensitive(), dto.isForgiveTypos());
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
                form.setForgiveTypos(shortAnswer.forgiveTypos());
            }
            case NumericContent numeric -> {
                form.setNumericValue(toText(numeric.value()));
                form.setNumericTolerance(toText(numeric.tolerance()));
            }
            case MatchingContent matching -> {
                form.setPairs(toPairForms(matching));
                form.setPartialCredit(matching.partialCredit());
            }
            case OrderingContent ordering -> {
                form.setOrderedItems(ordering.items().stream().map(TextItem::text).collect(Collectors.joining("\n")));
                form.setPartialCredit(ordering.partialCredit());
            }
            case GapFillContent gapFill -> {
                form.setGapText(GapText.format(gapFill));
                form.setCaseSensitive(gapFill.caseSensitive());
                form.setForgiveTypos(gapFill.forgiveTypos());
                form.setPartialCredit(gapFill.partialCredit());
            }
            case OpenContent open -> form.setReferenceAnswer(open.referenceAnswer());
        }
    }

    /**
     * Готовит вопрос попытки для студента вместе с сохранённым ответом. Верные ответы и эталон сюда не попадают.
     */
    public AttemptQuestionDto toAttemptQuestion(StudentAnswer question) {
        QuestionContent content = question.getContent();
        AnswerContent answer = question.getAnswer();
        List<OptionDto> options = switch (content) {
            case SingleChoiceContent single -> toChoiceOptions(single.options());
            case MultipleChoiceContent multiple -> toChoiceOptions(multiple.options());
            case MatchingContent matching -> toItemOptions(matching.options());
            case OrderingContent ordering -> {
                Map<String, TextItem> items = ordering.items().stream()
                        .collect(Collectors.toMap(TextItem::id, Function.identity()));
                List<OptionDto> shown = toItemOptions(ordering.shownOrder().stream().map(items::get).toList());
                yield answer instanceof ChoiceAnswer choice ? inOrder(shown, choice.optionIds()) : shown;
            }
            case GapFillContent _, TrueFalseContent _, ShortAnswerContent _, NumericContent _, OpenContent _ -> List.of();
        };
        List<OptionDto> items = content instanceof MatchingContent matching ? toItemOptions(matching.items()) : List.of();
        List<String> fragments = content instanceof GapFillContent gapFill ? gapFill.fragments() : List.of();
        return new AttemptQuestionDto(question.getId(), question.getQuestionText(), content.type(), question.getMaxPoints(),
                options, items, fragments, toSaved(question.getId(), answer));
    }

    /**
     * Возвращает сохранённый ответ в том же виде, в котором его присылает интерфейс.
     */
    private AnswerDto toSaved(Long id, AnswerContent answer) {
        return switch (answer) {
            case ChoiceAnswer choice -> new AnswerDto(id, choice.optionIds(), null, null, null);
            case TrueFalseAnswer trueFalse -> new AnswerDto(id, null, String.valueOf(trueFalse.value()), null, null);
            case MatchingAnswer matching -> new AnswerDto(id, null, null, matching.pairs(), null);
            case GapFillAnswer gapFill -> new AnswerDto(id, null, null, null, gapFill.values());
            case TextAnswer text -> new AnswerDto(id, null, text.text(), null, null);
            case null -> new AnswerDto(id, null, null, null, null);
        };
    }

    /**
     * Извлекает ответ студента из запроса.
     *
     * @return ответ или {@code null}, если студент ничего не ввёл
     */
    public AnswerContent toAnswer(QuestionContent content, AnswerDto input) {
        return switch (content) {
            case SingleChoiceContent _, MultipleChoiceContent _, OrderingContent _ -> {
                List<String> ids = input.selectedOptionIds();
                yield ids.isEmpty() ? null : new ChoiceAnswer(ids);
            }
            case TrueFalseContent _ -> switch (input.text()) {
                case "true" -> new TrueFalseAnswer(true);
                case "false" -> new TrueFalseAnswer(false);
                case null, default -> null;
            };
            case MatchingContent matching -> {
                // Берём только элементы этого вопроса: лишние ключи из запроса не сохраняем.
                Map<String, String> pairs = new LinkedHashMap<>();
                for (TextItem item : matching.items()) {
                    String optionId = input.pairs().get(item.id());
                    if (optionId != null && !optionId.isBlank()) {
                        pairs.put(item.id(), optionId);
                    }
                }
                yield pairs.isEmpty() ? null : new MatchingAnswer(pairs);
            }
            case GapFillContent gapFill -> {
                List<String> given = input.gaps();
                List<String> values = IntStream.range(0, gapFill.gaps().size())
                        .mapToObj(i -> i < given.size() ? strip(given.get(i)) : "")
                        .toList();
                yield values.stream().allMatch(String::isEmpty) ? null : new GapFillAnswer(values);
            }
            case ShortAnswerContent _, NumericContent _, OpenContent _ -> {
                String text = input.text();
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

    private MatchingContent toMatching(QuestionDto form) {
        List<TextItem> items = new ArrayList<>();
        Map<String, TextItem> options = new LinkedHashMap<>();
        Map<String, String> correct = new LinkedHashMap<>();
        for (MatchingPairDto pair : form.getPairs()) {
            String left = strip(pair.getLeft());
            String right = strip(pair.getRight());
            if (left.isEmpty() && right.isEmpty()) {
                continue;
            }
            // Одинаковый текст справа — один вариант, подходящий нескольким элементам.
            TextItem option = options.computeIfAbsent(right, TextItem::of);
            if (!left.isEmpty()) {
                TextItem item = TextItem.of(left);
                items.add(item);
                correct.put(item.id(), option.id());
            }
        }
        return new MatchingContent(items, List.copyOf(options.values()), correct, form.isPartialCredit());
    }

    private List<MatchingPairDto> toPairForms(MatchingContent content) {
        Map<String, String> optionTexts = content.options().stream()
                .collect(Collectors.toMap(TextItem::id, TextItem::text));
        List<MatchingPairDto> forms = new ArrayList<>();
        for (TextItem item : content.items()) {
            forms.add(toPairForm(item.text(), optionTexts.get(content.correct().get(item.id()))));
        }
        content.options().stream()
                .filter(option -> !content.correct().containsValue(option.id()))
                .forEach(option -> forms.add(toPairForm("", option.text())));
        return forms;
    }

    private MatchingPairDto toPairForm(String left, String right) {
        MatchingPairDto form = new MatchingPairDto();
        form.setLeft(left);
        form.setRight(right);
        return form;
    }

    private String strip(String text) {
        return text == null ? "" : text.strip();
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

    private List<OptionDto> toChoiceOptions(List<ChoiceOption> options) {
        return options.stream().map(option -> new OptionDto(option.id(), option.text())).toList();
    }

    private List<OptionDto> toItemOptions(List<TextItem> items) {
        return items.stream().map(item -> new OptionDto(item.id(), item.text())).toList();
    }

    /**
     * Расставляет элементы в заданном порядке. Не упомянутые в нём остаются в конце: ответ пришёл из запроса и может быть неполным.
     */
    private List<OptionDto> inOrder(List<OptionDto> options, List<String> ids) {
        return options.stream()
                .sorted(Comparator.comparingInt(option -> ids.contains(option.id()) ? ids.indexOf(option.id()) : ids.size()))
                .toList();
    }
}
