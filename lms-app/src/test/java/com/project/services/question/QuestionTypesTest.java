package com.project.services.question;

import com.project.grading.api.OpenAnswerGrade;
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
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * Правила видов вопросов: проверка содержимого и баллы. Spring и БД не нужны.
 */
class QuestionTypesTest {

    private static final List<ChoiceOption> TWO_CORRECT = List.of(
            new ChoiceOption("a", "TCP", true),
            new ChoiceOption("b", "UDP", true),
            new ChoiceOption("c", "HTTP", false),
            new ChoiceOption("d", "IP", false));

    private static final SingleChoiceContent SINGLE = new SingleChoiceContent(List.of(
            new ChoiceOption("a", "4", true),
            new ChoiceOption("b", "5", false)));

    private final QuestionTypes types = new QuestionTypes(List.of(
            new SingleChoiceHandler(),
            new MultipleChoiceHandler(),
            new TrueFalseHandler(),
            new ShortAnswerHandler(),
            new NumericHandler(),
            new MatchingHandler(),
            new OrderingHandler(),
            new GapFillHandler(),
            new OpenQuestionHandler(request -> new OpenAnswerGrade(request.maxPoints() / 2))));

    @ParameterizedTest
    @CsvSource({"a, 10", "b, 0", "unknown, 0", "a;b, 0", "a;a, 0"})
    void gradesSingleChoice(String selected, float expected) {
        assertThat(types.grade(SINGLE, choice(selected), 10)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"a;b, 10", "b;a, 10", "a, 0", "a;b;c, 0", "a;a, 0", "c;d, 0"})
    void gradesMultipleChoiceStrictly(String selected, float expected) {
        assertThat(types.grade(new MultipleChoiceContent(TWO_CORRECT, false), choice(selected), 10)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"a;b, 10", "a, 5", "a;a, 5", "a;b;c, 5", "a;c, 0", "c, 0", "a;b;c;d, 0"})
    void gradesMultipleChoicePartially(String selected, float expected) {
        assertThat(types.grade(new MultipleChoiceContent(TWO_CORRECT, true), choice(selected), 10)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"true, true, 10", "true, false, 0", "false, false, 10", "false, true, 0"})
    void gradesTrueFalse(boolean correct, boolean given, float expected) {
        assertThat(types.grade(new TrueFalseContent(correct), new TrueFalseAnswer(given), 10)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "Пётр Первый, false, 10",
            "'  петр   первый ', false, 10",
            "петр первый, true, 0",
            "Петр Первый, true, 10",
            "Пётр I, false, 10",
            "Пётр, false, 0"})
    void gradesShortAnswer(String given, boolean caseSensitive, float expected) {
        var content = new ShortAnswerContent(List.of("Пётр Первый", "Пётр I"), caseSensitive, false);

        assertThat(types.grade(content, new TextAnswer(given), 10)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "'3,14', 10", "3.14, 10", "3.13, 10", "3.15, 10", "' +3,1400 ', 10",
            "3.151, 0", "-3.14, 0", "3, 0", "пи, 0", "1e999999999, 0", "'3,1,4', 0"})
    void gradesNumericAnswer(String given, float expected) {
        var content = new NumericContent(new BigDecimal("3.14"), new BigDecimal("0.01"));

        assertThat(types.grade(content, new TextAnswer(given), 10)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"-1500, 10", "−1500, 10", "-1 500, 10", "1500, 0"})
    void numericAnswerAcceptsMinusSignAndSpaces(String given, float expected) {
        var content = new NumericContent(new BigDecimal("-1500"), BigDecimal.ZERO);

        assertThat(types.grade(content, new TextAnswer(given), 10)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "1=x;2=y;3=x, false, 9", "1=x;2=y;3=x, true, 9",
            "1=x;2=y;3=z, false, 0", "1=x;2=y;3=z, true, 6",
            "1=x, true, 3", "4=x, true, 0"})
    void gradesMatching(String pairs, boolean partialCredit, float expected) {
        Map<String, String> given = Arrays.stream(pairs.split(";")).map(pair -> pair.split("="))
                .collect(Collectors.toMap(pair -> pair[0], pair -> pair[1]));

        assertThat(types.grade(matching(partialCredit), new MatchingAnswer(given), 9)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "a;b;c, false, 9", "a;b;c, true, 9",
            "a;c;b, false, 0", "a;c;b, true, 3",
            "b;c;a, true, 0", "a;a;a, true, 3", "a;b, false, 0", "a;b, true, 6"})
    void gradesOrdering(String order, boolean partialCredit, float expected) {
        var content = new OrderingContent(items("a", "b", "c"), List.of(), partialCredit);

        assertThat(types.grade(content, choice(order), 9)).isEqualTo(expected);
    }

    @RepeatedTest(20)
    void untouchedOrderingScoresZero() {
        var arranged = (OrderingContent) types.arrange(new OrderingContent(items("a", "b", "c", "d"), List.of(), true));

        assertThat(arranged.shownOrder()).containsExactlyInAnyOrder("a", "b", "c", "d");
        assertThat(types.grade(arranged, new ChoiceAnswer(arranged.shownOrder()), 10)).isZero();
    }

    @ParameterizedTest
    @CsvSource({
            "TCP;транспортном, false, 10", " tcp ;Четвертом, false, 10",
            "TCP;сетевом, false, 0", "TCP;сетевом, true, 5", "TCP, true, 5", "транспортном;TCP, true, 0"})
    void gradesGapFill(String values, boolean partialCredit, float expected) {
        var content = GapText.parse("Протокол [[TCP]] на [[транспортном|четвёртом]] уровне", false, false, partialCredit);

        assertThat(types.grade(content, new GapFillAnswer(List.of(values.split(";"))), 10)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "четвёртый, чотертый, true", "четвёртый, етвертый, true", "маршрутизатор, маршрутизатро, true",
            "router, ruoter, true", "четвёртый, чотиртый, false",
            "TCP, UDP, false", "HTTP, HTTPS, false", "HTTPS, HTTP, false", "Windows10, Windows11, false",
            "интернет, интранет, false", "четвёртый, третий, false",
            "транспортный уровень, траспортный уровнь, true", "транспортный уровень, транспортный, false",
            "синхронный, асинхронный, true"})
    void forgivesTypos(String accepted, String given, boolean expected) {
        assertThat(TextMatcher.matchesAny(given, List.of(accepted), false, true)).isEqualTo(expected);
        assertThat(TextMatcher.matchesAny(given, List.of(accepted), false, false)).isFalse();
    }

    @Test
    void parsesAndFormatsGapText() {
        String text = "[[ int | long ]] x = [[a[0]]];\nmatrix[b[1]] = 2;";
        GapFillContent content = GapText.parse(text.replace("\n", "\r\n"), true, false, false);

        assertThat(content.fragments()).containsExactly("", " x = ", ";\nmatrix[b[1]] = 2;");
        assertThat(content.gaps()).containsExactly(List.of("int", "long"), List.of("a[0]"));
        assertThat(types.validate(content)).isEmpty();
        assertThat(GapText.parse(GapText.format(content), true, false, false)).isEqualTo(content);
    }

    @Test
    void gradesOpenAnswerWithGrader() {
        assertThat(types.grade(new OpenContent("Эталон"), new TextAnswer("Ответ"), 10)).isEqualTo(5f);
    }

    @Test
    void missingOrForeignAnswerScoresZero() {
        assertThat(types.grade(SINGLE, null, 10)).isZero();
        assertThat(types.grade(SINGLE, new TextAnswer("4"), 10)).isZero();
        assertThat(types.grade(new OpenContent("Эталон"), choice("a"), 10)).isZero();
    }

    @Test
    void acceptsCorrectContent() {
        assertThat(types.validate(SINGLE)).isEmpty();
        assertThat(types.validate(new MultipleChoiceContent(TWO_CORRECT, true))).isEmpty();
        assertThat(types.validate(new OpenContent("Эталон"))).isEmpty();
    }

    @Test
    void rejectsIncorrectContent() {
        assertInvalid(new SingleChoiceContent(TWO_CORRECT), "ровно 1");
        assertInvalid(new SingleChoiceContent(List.of(new ChoiceOption("a", "4", true))), "минимум 2");
        assertInvalid(new SingleChoiceContent(List.of(
                new ChoiceOption("a", "4", true), new ChoiceOption("b", " ", false))), "Заполните текст");
        assertInvalid(new MultipleChoiceContent(TWO_CORRECT.subList(2, 4), false), "минимум 1");
        assertInvalid(new ShortAnswerContent(List.of(), false, false), "допустимый ответ");
        assertInvalid(new ShortAnswerContent(List.of("TCP"), true, true), "регистр");
        assertInvalid(GapText.parse("[[TCP]]", true, true, false), "регистр");
        assertInvalid(new NumericContent(null, BigDecimal.ZERO), "верный ответ числом");
        assertInvalid(new NumericContent(BigDecimal.ONE, null), "отклонение");
        assertInvalid(new NumericContent(BigDecimal.ONE, new BigDecimal("-1")), "отклонение");
        assertInvalid(new MatchingContent(items("1"), items("x", "y"), Map.of("1", "x"), false), "минимум 2 пары");
        assertInvalid(new MatchingContent(items("1", "2"), items("x"), Map.of("1", "x", "2", "x"), false), "2 разных варианта");
        assertInvalid(new MatchingContent(items("1", "2"), items("x", ""), Map.of("1", "x", "2", ""), false), "правую часть");
        assertInvalid(new MatchingContent(items("1", "1"), items("x", "y"), Map.of("1", "x"), false), "не должны повторяться");
        assertInvalid(new OrderingContent(items("a", "b"), List.of(), false), "минимум 3");
        assertInvalid(new OrderingContent(items("a", "b", "a"), List.of(), false), "не должны повторяться");
        assertInvalid(GapText.parse("Без пропусков", false, false, false), "хотя бы один пропуск");
        assertInvalid(GapText.parse(null, false, false, false), "хотя бы один пропуск");
        assertInvalid(GapText.parse("Текст [[ответ", false, false, false), "Закройте");
        assertInvalid(GapText.parse("Текст [[ответ, [[TCP]]", false, false, false), "Закройте");
        assertInvalid(GapText.parse("[[".repeat(500_000), false, false, false), "Закройте");
        assertInvalid(GapText.parse("Текст [[ответ\n]]", false, false, false), "Закройте");
        assertInvalid(GapText.parse("[[" + "a".repeat(1_000_000), false, false, false), "Закройте");
        assertInvalid(GapText.parse("Текст [[ | ]]", false, false, false), "верный ответ в каждом");
        assertInvalid(GapText.parse("[[a]] ".repeat(51), false, false, false), "не больше 50");
        assertInvalid(new OpenContent(" "), "эталонный ответ");
    }

    @Test
    void arrangeKeepsOptionsAndSettings() {
        var arranged = (MultipleChoiceContent) types.arrange(new MultipleChoiceContent(TWO_CORRECT, true));

        assertThat(arranged.options()).containsExactlyInAnyOrderElementsOf(TWO_CORRECT);
        assertThat(arranged.partialCredit()).isTrue();
    }

    @Test
    void failsWhenTypeHasNoHandler() {
        assertThatIllegalStateException().isThrownBy(() -> new QuestionTypes(List.of(new SingleChoiceHandler())));
    }

    private void assertInvalid(QuestionContent content, String message) {
        assertThat(types.validate(content)).singleElement().asString().contains(message);
    }

    /**
     * Три элемента, вариант «x» подходит двум, «z» — лишний.
     */
    private static MatchingContent matching(boolean partialCredit) {
        return new MatchingContent(items("1", "2", "3"), items("x", "y", "z"), Map.of("1", "x", "2", "y", "3", "x"), partialCredit);
    }

    private static List<TextItem> items(String... names) {
        return Arrays.stream(names).map(name -> new TextItem(name, name)).toList();
    }

    private static ChoiceAnswer choice(String ids) {
        return new ChoiceAnswer(List.of(ids.split(";")));
    }
}
