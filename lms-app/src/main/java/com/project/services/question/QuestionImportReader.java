package com.project.services.question;

import com.fasterxml.jackson.annotation.Nulls;
import com.project.dto.course.tests.AnswerOptionDto;
import com.project.dto.course.tests.ImportedQuestion;
import com.project.dto.course.tests.MatchingPairDto;
import com.project.dto.course.tests.QuestionDto;
import com.project.models.enums.QuestionType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.exc.StreamConstraintsException;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.exc.InvalidTypeIdException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Читает вопросы из JSON-файла преподавателя и проверяет их по правилам формы.
 * <p>
 * Файл считается недоверенным: размер, вложенность и длина строк ограничены, неизвестные и повторяющиеся
 * поля не принимаются.
 */
@Component
@RequiredArgsConstructor
public class QuestionImportReader {

    public static final int MAX_FILE_SIZE = 1024 * 1024;

    static final int MAX_QUESTIONS = 200;

    private static final int VERSION = 1;
    private static final int MAX_STRING_LENGTH = 10_000;
    private static final int MAX_LIST_SIZE = 100;
    private static final int MAX_SHOWN_ERRORS = 50;
    private static final int MAX_SHOWN_NAME_LENGTH = 50;
    private static final int MAX_NUMBER_SCALE = 30;

    /**
     * Управляющие символы и половинки суррогатных пар: PostgreSQL такие строки не сохранит.
     */
    private static final Pattern FORBIDDEN_CHARACTERS = Pattern.compile("[\\p{Cntrl}&&[^\\n\\r\\t]]|\\p{Cs}");

    private static final JsonMapper MAPPER = JsonMapper.builder(JsonFactory.builder()
                    .streamReadConstraints(StreamReadConstraints.builder()
                            .maxDocumentLength(MAX_FILE_SIZE)
                            .maxNestingDepth(10)
                            .maxStringLength(MAX_STRING_LENGTH)
                            .maxNameLength(100)
                            .maxNumberLength(100)
                            .build())
                    .build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                    DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            // Пропущенная галочка означает «выключено», а 2.5 балла не округляются молча.
            .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES,
                    DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .changeDefaultNullHandling(nulls -> nulls.withContentNulls(Nulls.FAIL))
            .build();

    private final QuestionTypes questionTypes;
    private final QuestionFormMapper formMapper;
    private final Validator validator;

    /**
     * Читает файл целиком.
     *
     * @return вопросы в виде заполненных форм, готовые к сохранению
     * @throws QuestionImportException если в файле есть хотя бы одна ошибка
     */
    public List<QuestionDto> read(byte[] json) throws QuestionImportException {
        List<JsonNode> nodes = readFile(json);
        List<QuestionDto> forms = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < nodes.size(); i++) {
            String prefix = "Вопрос " + (i + 1) + ": ";
            List<String> questionErrors = new ArrayList<>();
            QuestionDto form = readQuestion(nodes.get(i), questionErrors);
            if (questionErrors.isEmpty()) {
                forms.add(form);
            }
            questionErrors.forEach(error -> errors.add(prefix + error));
        }
        if (errors.size() > MAX_SHOWN_ERRORS) {
            int hidden = errors.size() - MAX_SHOWN_ERRORS;
            errors.subList(MAX_SHOWN_ERRORS, errors.size()).clear();
            errors.add("Показаны первые " + MAX_SHOWN_ERRORS + " ошибок, ещё не показано: " + hidden + ".");
        }
        if (!errors.isEmpty()) {
            throw new QuestionImportException(errors);
        }
        return forms;
    }

    private List<JsonNode> readFile(byte[] json) throws QuestionImportException {
        if (json.length == 0) {
            throw rejected("Выберите файл с вопросами.");
        }
        if (json.length > MAX_FILE_SIZE) {
            throw rejected("Файл должен быть не больше 1 МБ.");
        }
        QuestionFile file;
        try {
            file = MAPPER.readValue(json, QuestionFile.class);
        } catch (StreamConstraintsException e) {
            throw rejected("В файле слишком длинный текст (больше " + MAX_STRING_LENGTH + " символов), слишком длинное число "
                    + "или слишком глубокая вложенность.");
        } catch (JacksonException e) {
            throw rejected(e instanceof MismatchedInputException && !e.getPath().isEmpty()
                    ? "Ошибка в файле: " + describe(e) : syntaxError(e));
        }
        if (file == null || file.version() == null || file.version() != VERSION) {
            throw rejected("Укажите в начале файла версию формата: \"version\": " + VERSION + ".");
        }
        if (file.questions() == null || file.questions().isEmpty()) {
            throw rejected("В файле нет вопросов: добавьте их в список \"questions\".");
        }
        if (file.questions().size() > MAX_QUESTIONS) {
            throw rejected("В файле может быть не больше " + MAX_QUESTIONS + " вопросов.");
        }
        return file.questions();
    }

    private QuestionDto readQuestion(JsonNode node, List<String> errors) {
        if (!node.isObject()) {
            errors.add("ожидается объект в фигурных скобках.");
            return null;
        }
        checkValues(node, errors);
        if (!errors.isEmpty()) {
            return null;
        }
        ImportedQuestion question;
        try {
            question = MAPPER.treeToValue(node, ImportedQuestion.class);
        } catch (JacksonException e) {
            errors.add(describe(e));
            return null;
        }
        QuestionDto form = toForm(question, errors);
        validator.validate(form).stream()
                .map(ConstraintViolation::getMessage)
                .sorted()
                .forEach(message -> errors.add(message + "."));
        errors.addAll(questionTypes.validate(formMapper.toContent(form)));
        return form;
    }

    private void checkValues(JsonNode node, List<String> errors) {
        if (node.isString() && FORBIDDEN_CHARACTERS.matcher(node.stringValue()).find()) {
            errors.add("в тексте есть недопустимые управляющие символы.");
        }
        if (node.isArray() && node.size() > MAX_LIST_SIZE) {
            errors.add("в одном списке может быть не больше " + MAX_LIST_SIZE + " элементов.");
            return;
        }
        node.values().forEach(child -> checkValues(child, errors));
    }

    private QuestionDto toForm(ImportedQuestion question, List<String> errors) {
        QuestionDto form = new QuestionDto();
        form.setText(question.text());
        if (question.points() != null) {
            form.setPoints(question.points());
        }
        switch (question) {
            case ImportedQuestion.Single single -> {
                form.setType(QuestionType.SINGLE);
                form.setAnswers(toOptions(single.options()));
            }
            case ImportedQuestion.Multiple multiple -> {
                form.setType(QuestionType.MULTIPLE);
                form.setAnswers(toOptions(multiple.options()));
                form.setPartialCredit(multiple.partialCredit());
            }
            case ImportedQuestion.TrueFalse trueFalse -> {
                form.setType(QuestionType.TRUE_FALSE);
                if (trueFalse.correct() == null) {
                    errors.add("Укажите в поле «correct», верно ли утверждение: true или false.");
                } else {
                    form.setCorrectAnswer(trueFalse.correct());
                }
            }
            case ImportedQuestion.ShortAnswer shortAnswer -> {
                form.setType(QuestionType.SHORT_ANSWER);
                form.setAcceptedAnswers(toLines("answers", shortAnswer.answers(), errors));
                form.setCaseSensitive(shortAnswer.caseSensitive());
                form.setForgiveTypos(shortAnswer.forgiveTypos());
            }
            case ImportedQuestion.Numeric numeric -> {
                form.setType(QuestionType.NUMERIC);
                form.setNumericValue(toText(numeric.value()));
                form.setNumericTolerance(toText(numeric.tolerance()));
            }
            case ImportedQuestion.Matching matching -> {
                form.setType(QuestionType.MATCHING);
                form.setPairs(toPairs(matching.pairs()));
                form.setPartialCredit(matching.partialCredit());
            }
            case ImportedQuestion.Ordering ordering -> {
                form.setType(QuestionType.ORDERING);
                form.setOrderedItems(toLines("items", ordering.items(), errors));
                form.setPartialCredit(ordering.partialCredit());
            }
            case ImportedQuestion.GapFill gapFill -> {
                form.setType(QuestionType.GAP_FILL);
                form.setGapText(gapFill.gapText());
                form.setCaseSensitive(gapFill.caseSensitive());
                form.setForgiveTypos(gapFill.forgiveTypos());
                form.setPartialCredit(gapFill.partialCredit());
            }
            case ImportedQuestion.Open open -> {
                form.setType(QuestionType.OPEN);
                form.setReferenceAnswer(open.referenceAnswer());
            }
        }
        return form;
    }

    private List<AnswerOptionDto> toOptions(List<ImportedQuestion.Option> options) {
        return orEmpty(options).stream().map(option -> {
            AnswerOptionDto form = new AnswerOptionDto();
            form.setText(option.text());
            form.setCorrect(option.correct());
            return form;
        }).toList();
    }

    private List<MatchingPairDto> toPairs(List<ImportedQuestion.Pair> pairs) {
        return orEmpty(pairs).stream().map(pair -> {
            MatchingPairDto form = new MatchingPairDto();
            form.setLeft(pair.left());
            form.setRight(pair.right());
            return form;
        }).toList();
    }

    /**
     * В форме каждый элемент занимает строку, поэтому перевод строки внутри элемента разделил бы его надвое.
     */
    private String toLines(String field, List<String> values, List<String> errors) {
        if (orEmpty(values).stream().anyMatch(value -> value.lines().count() > 1)) {
            errors.add("В элементах списка «" + field + "» не должно быть переводов строки.");
        }
        return String.join("\n", orEmpty(values));
    }

    /**
     * Число вида 1e999999999 не разворачивается в обычную запись: она заняла бы всю память.
     */
    private String toText(BigDecimal number) {
        if (number == null) {
            return null;
        }
        return Math.abs((long) number.scale()) <= MAX_NUMBER_SCALE ? number.toPlainString() : number.toString();
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static QuestionImportException rejected(String error) {
        return new QuestionImportException(List.of(error));
    }

    private static String syntaxError(JacksonException e) {
        String place = e.getLocation() == null || e.getLocation().getLineNr() < 1 ? ""
                : " Ошибка около строки " + e.getLocation().getLineNr() + ", столбца " + e.getLocation().getColumnNr() + ".";
        return "Файл не удалось прочитать: нужен JSON в кодировке UTF-8 без повторяющихся полей." + place;
    }

    /**
     * Сообщения Jackson не показываются: они на английском и раскрывают имена классов.
     */
    private static String describe(JacksonException e) {
        if (e instanceof UnrecognizedPropertyException unknown) {
            return "неизвестное поле «" + shorten(unknown.getPropertyName()) + "».";
        }
        if (e instanceof InvalidTypeIdException) {
            return "укажите вид вопроса в поле «type»: "
                    + Arrays.stream(QuestionType.values()).map(Enum::name).collect(Collectors.joining(", ")) + ".";
        }
        StringBuilder path = new StringBuilder();
        for (JacksonException.Reference reference : e.getPath()) {
            if (reference.getPropertyName() == null) {
                path.append('[').append(reference.getIndex() + 1).append(']');
            } else {
                path.append(path.isEmpty() ? "" : ".").append(reference.getPropertyName());
            }
        }
        return "неверное значение в поле «" + shorten(path.toString()) + "».";
    }

    private static String shorten(String name) {
        return name.length() <= MAX_SHOWN_NAME_LENGTH ? name : name.substring(0, MAX_SHOWN_NAME_LENGTH) + "…";
    }

    /**
     * Файл читается в два шага, чтобы показать ошибки сразу во всех вопросах, а не только в первом.
     */
    private record QuestionFile(Integer version, List<JsonNode> questions) {
    }
}
