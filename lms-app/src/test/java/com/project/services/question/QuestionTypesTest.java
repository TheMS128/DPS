package com.project.services.question;

import com.project.grading.api.OpenAnswerGrade;
import com.project.models.question.ChoiceAnswer;
import com.project.models.question.ChoiceOption;
import com.project.models.question.MultipleChoiceContent;
import com.project.models.question.OpenContent;
import com.project.models.question.QuestionContent;
import com.project.models.question.SingleChoiceContent;
import com.project.models.question.TextAnswer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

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

    private static ChoiceAnswer choice(String ids) {
        return new ChoiceAnswer(List.of(ids.split(";")));
    }
}
