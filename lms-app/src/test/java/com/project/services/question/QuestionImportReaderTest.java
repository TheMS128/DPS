package com.project.services.question;

import com.project.dto.course.tests.QuestionDto;
import com.project.models.enums.QuestionType;
import com.project.models.question.GapFillContent;
import com.project.models.question.NumericContent;
import com.project.models.question.QuestionContent;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Чтение файла импорта, без Spring и БД.
 */
class QuestionImportReaderTest {

    private final QuestionFormMapper mapper = new QuestionFormMapper();
    private final QuestionImportReader reader = new QuestionImportReader(
            new QuestionTypes(List.of(
                    new SingleChoiceHandler(), new MultipleChoiceHandler(), new TrueFalseHandler(), new ShortAnswerHandler(),
                    new NumericHandler(), new MatchingHandler(), new OrderingHandler(), new GapFillHandler(),
                    new OpenQuestionHandler(request -> null))),
            mapper,
            Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void exampleForTeachersContainsEveryType() throws Exception {
        byte[] example = getClass().getResourceAsStream("/static/examples/questions.json").readAllBytes();

        List<QuestionDto> questions = reader.read(example);

        assertThat(questions).extracting(QuestionDto::getType).containsExactly(QuestionType.values());
        assertThat(questions).extracting(QuestionDto::getPoints).containsExactly(2, 4, 1, 1, 1, 2, 3, 2, 5);
        assertThat(content(questions, QuestionType.NUMERIC))
                .isEqualTo(new NumericContent(new BigDecimal("3.14"), new BigDecimal("0.01")));
        assertThat(content(questions, QuestionType.GAP_FILL)).isEqualTo(new GapFillContent(
                List.of("Протокол ", " работает на ", " уровне."),
                List.of(List.of("TCP"), List.of("транспортном", "четвёртом")), false, false, true));
    }

    @Test
    void acceptsByteOrderMarkAndSmallNumbers() throws Exception {
        String json = file("{'type':'NUMERIC','text':'?','value':0.0000001}");

        List<QuestionDto> questions = reader.read(("\uFEFF" + json).getBytes(StandardCharsets.UTF_8));

        assertThat(content(questions, QuestionType.NUMERIC))
                .isEqualTo(new NumericContent(new BigDecimal("0.0000001"), BigDecimal.ZERO));
    }

    @Test
    void reportsErrorsOfAllQuestions() {
        assertThat(errors(file("""
                {'type':'TRUE_FALSE','text':'Верный вопрос','correct':true},
                {'type':'TRUE_FALSE','text':' ','points':101},
                {'type':'ORDERING','text':'?','items':['a','b']}""")))
                .containsExactly(
                        "Вопрос 2: Укажите в поле «correct», верно ли утверждение: true или false.",
                        "Вопрос 2: Баллы должны быть до 100.",
                        "Вопрос 2: Текст вопроса обязателен.",
                        "Вопрос 3: Добавьте минимум 3 элемента последовательности.");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "{'type':'OPEN','text':'?','referenceAnswer':'a','id':5}                       | неизвестное поле «id»",
            "{'type':'SINGLE','text':'?','options':[{'text':'a','correct':'да'}]}          | «options[1].correct»",
            "{'type':'SINGLE','text':'?','options':[null]}                                 | «options",
            "{'type':'SHORT_ANSWER','text':'?','answers':'TCP'}                            | «answers»",
            "{'type':'SHORT_ANSWER','text':'?','answers':['a\\nb']}                        | переводов строки",
            "{'type':'SHORT_ANSWER','text':'?','answers':['a\\u0000']}                     | управляющие символы",
            "{'type':'SHORT_ANSWER','text':'\\ud800','answers':['a']}                      | управляющие символы",
            "{'type':'NUMERIC','text':'?','value':1e999999999}                             | верный ответ числом",
            "{'type':'NUMERIC','text':'?','value':1,'tolerance':-1}                        | не меньше 0",
            "{'type':'OPEN','text':'?','points':2.5,'referenceAnswer':'a'}                 | «points»",
            "{'type':'MULTIPLE','text':'?','options':[{'correct':true},{'text':'b'}]}       | текст всех вариантов",
            "{'type':'GAP_FILL','text':'?'}                                                | хотя бы один пропуск",
            "{'type':'java.lang.Runtime','text':'?'}                                       | вид вопроса",
            "{'type':'com.project.models.User','text':'?'}                                 | вид вопроса",
            "{'text':'?'}                                                                  | вид вопроса",
            "[]                                                                            | ожидается объект"})
    void rejectsQuestion(String question, String error) {
        assertThat(errors(file(question))).hasSize(1).first().asString().startsWith("Вопрос 1: ").contains(error);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "``                                   | Выберите файл",
            "null                                 | версию формата",
            "{'questions':[]}                     | версию формата",
            "{'version':2,'questions':[]}         | версию формата",
            "{'version':1}                        | нет вопросов",
            "{'version':1,'questions':[]}         | нет вопросов",
            "{'version':1,'questions':{}}         | «questions»",
            "{'version':1,'extra':1}              | «extra»",
            "{'version':1,'version':1}            | повторяющихся",
            "{'version':1,'questions':[}          | строки 1",
            "{'version':1,'questions':[]} {}      | не удалось прочитать",
            "[1]                                  | не удалось прочитать",
            "{'version':1,'questions':[[[[[[[[[[[]]]]]]]]]]]} | вложенность"})
    void rejectsFile(String json, String error) {
        assertThat(errors(json.replace('\'', '"'))).hasSize(1).first().asString().contains(error);
    }

    @ParameterizedTest
    @ValueSource(ints = {QuestionImportReader.MAX_FILE_SIZE + 1, 20_000})
    void rejectsHugeText(int length) {
        assertThat(errors(file("{'type':'OPEN','text':'" + "a".repeat(length) + "','referenceAnswer':'a'}"))).hasSize(1);
    }

    @Test
    void limitsQuestionsListsAndShownErrors() {
        String invalid = "{'type':'OPEN','text':'?'}";

        assertThat(errors(file(repeat(invalid, QuestionImportReader.MAX_QUESTIONS + 1)))).hasSize(1).first().asString().contains("200");
        assertThat(errors(file(repeat(invalid, 60)))).hasSize(51).last().asString().contains("ещё не показано: 10");
        assertThat(errors(file("{'type':'SHORT_ANSWER','text':'?','answers':[" + repeat("'a'", 101) + "]}")))
                .hasSize(1).first().asString().contains("не больше 100");
    }

    @Test
    void rejectsWrongEncoding() {
        byte[] json = file("{'type':'OPEN','text':'Вопрос','referenceAnswer':'Ответ'}").getBytes(Charset.forName("windows-1251"));

        assertThat(errors(json)).hasSize(1).first().asString().contains("UTF-8");
    }

    private QuestionContent content(List<QuestionDto> questions, QuestionType type) {
        return questions.stream().filter(question -> question.getType() == type).map(mapper::toContent).findFirst().orElseThrow();
    }

    private List<String> errors(String json) {
        return errors(json.getBytes(StandardCharsets.UTF_8));
    }

    private List<String> errors(byte[] json) {
        return catchThrowableOfType(QuestionImportException.class, () -> reader.read(json)).getErrors();
    }

    private static String repeat(String element, int count) {
        return String.join(",", java.util.Collections.nCopies(count, element));
    }

    private static String file(String questions) {
        return "{'version':1,'questions':[%s]}".formatted(questions).replace('\'', '"');
    }
}
