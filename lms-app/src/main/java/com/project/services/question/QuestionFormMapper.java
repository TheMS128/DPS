package com.project.services.question;

import com.project.dto.course.tests.AnswerOptionDto;
import com.project.dto.course.tests.AnswerOptionTakeDto;
import com.project.dto.course.tests.MatchingPairDto;
import com.project.dto.course.tests.QuestionDto;
import com.project.dto.course.tests.QuestionTakeDto;
import com.project.dto.course.tests.UserAnswerInputDto;
import com.project.models.enums.QuestionType;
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
     * Заполняет вопрос для студента. Верные ответы и эталон сюда не попадают.
     */
    public void fillTakeForm(QuestionTakeDto form, QuestionContent content) {
        form.setType(content.type());
        switch (content) {
            case SingleChoiceContent single -> form.setOptions(toTakeOptions(single.options()));
            case MultipleChoiceContent multiple -> form.setOptions(toTakeOptions(multiple.options()));
            case MatchingContent matching -> {
                form.setItems(toTakeItems(matching.items()));
                form.setOptions(toTakeItems(matching.options()));
            }
            case OrderingContent ordering -> {
                Map<String, TextItem> items = ordering.items().stream()
                        .collect(Collectors.toMap(TextItem::id, Function.identity()));
                form.setOptions(toTakeItems(ordering.shownOrder().stream().map(items::get).toList()));
            }
            case GapFillContent gapFill -> form.setFragments(gapFill.fragments());
            case TrueFalseContent _, ShortAnswerContent _, NumericContent _, OpenContent _ -> form.setOptions(List.of());
        }
    }

    /**
     * Возвращает на форму студента сохранённый ответ.
     *
     * @param form   форма, уже заполненная вопросом
     * @param answer ответ или {@code null}, если его ещё нет
     */
    public void fillSavedAnswer(QuestionTakeDto form, AnswerContent answer) {
        UserAnswerInputDto saved = form.getSaved();
        switch (answer) {
            case ChoiceAnswer choice when form.getType() == QuestionType.ORDERING ->
                    form.setOptions(inOrder(form.getOptions(), choice.optionIds()));
            case ChoiceAnswer choice -> saved.setSelectedOptionIds(choice.optionIds());
            case TrueFalseAnswer trueFalse -> saved.setTextAnswer(String.valueOf(trueFalse.value()));
            case MatchingAnswer matching -> saved.setPairs(matching.pairs());
            case GapFillAnswer gapFill -> saved.setGaps(gapFill.values());
            case TextAnswer text -> saved.setTextAnswer(text.text());
            case null -> { }
        }
    }

    /**
     * Извлекает ответ студента из формы.
     *
     * @return ответ или {@code null}, если студент ничего не ввёл
     */
    public AnswerContent toAnswer(QuestionContent content, UserAnswerInputDto input) {
        return switch (content) {
            case SingleChoiceContent _, MultipleChoiceContent _, OrderingContent _ -> {
                List<String> ids = input.getSelectedOptionIds();
                yield ids == null || ids.isEmpty() ? null : new ChoiceAnswer(List.copyOf(ids));
            }
            case TrueFalseContent _ -> switch (input.getTextAnswer()) {
                case "true" -> new TrueFalseAnswer(true);
                case "false" -> new TrueFalseAnswer(false);
                case null, default -> null;
            };
            case MatchingContent matching -> {
                // Берём только элементы этого вопроса: лишние ключи из запроса не сохраняем.
                Map<String, String> pairs = new LinkedHashMap<>();
                for (TextItem item : matching.items()) {
                    String optionId = input.getPairs().get(item.id());
                    if (optionId != null && !optionId.isBlank()) {
                        pairs.put(item.id(), optionId);
                    }
                }
                yield pairs.isEmpty() ? null : new MatchingAnswer(pairs);
            }
            case GapFillContent gapFill -> {
                List<String> given = input.getGaps();
                List<String> values = IntStream.range(0, gapFill.gaps().size())
                        .mapToObj(i -> i < given.size() ? strip(given.get(i)) : "")
                        .toList();
                yield values.stream().allMatch(String::isEmpty) ? null : new GapFillAnswer(values);
            }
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

    private List<AnswerOptionTakeDto> toTakeOptions(List<ChoiceOption> options) {
        return options.stream().map(option -> toTakeOption(option.id(), option.text())).toList();
    }

    private List<AnswerOptionTakeDto> toTakeItems(List<TextItem> items) {
        return items.stream().map(item -> toTakeOption(item.id(), item.text())).toList();
    }

    /**
     * Расставляет элементы в заданном порядке. Не упомянутые в нём остаются в конце: ответ пришёл из запроса и может быть неполным.
     */
    private List<AnswerOptionTakeDto> inOrder(List<AnswerOptionTakeDto> options, List<String> ids) {
        return options.stream()
                .sorted(Comparator.comparingInt(option -> ids.contains(option.getId()) ? ids.indexOf(option.getId()) : ids.size()))
                .toList();
    }

    private AnswerOptionTakeDto toTakeOption(String id, String text) {
        AnswerOptionTakeDto form = new AnswerOptionTakeDto();
        form.setId(id);
        form.setText(text);
        return form;
    }
}
