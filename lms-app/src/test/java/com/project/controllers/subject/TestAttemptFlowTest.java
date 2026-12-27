package com.project.controllers.subject;

import com.project.dto.api.AnswerDto;
import com.project.dto.api.AttemptDto;
import com.project.dto.api.AttemptQuestionDto;
import com.project.dto.api.OptionDto;
import com.project.dto.course.tests.MatchingPairDto;
import com.project.dto.course.tests.QuestionDto;
import com.project.models.Group;
import com.project.models.Question;
import com.project.models.StudentAnswer;
import com.project.models.Subject;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.QuestionType;
import com.project.models.enums.Role;
import com.project.models.question.ChoiceAnswer;
import com.project.models.question.ChoiceOption;
import com.project.models.question.GapFillAnswer;
import com.project.models.question.GapFillContent;
import com.project.models.question.MatchingAnswer;
import com.project.models.question.MultipleChoiceContent;
import com.project.models.question.NumericContent;
import com.project.models.question.QuestionContent;
import com.project.models.question.ShortAnswerContent;
import com.project.models.question.SingleChoiceContent;
import com.project.models.question.TrueFalseContent;
import com.project.services.coursecontent.CourseSectionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static com.project.controllers.subject.Answers.choice;
import static com.project.controllers.subject.Answers.gaps;
import static com.project.controllers.subject.Answers.pairs;
import static com.project.controllers.subject.Answers.text;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Прохождение теста целиком: контроллер, сервисы и БД без заглушек.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TestAttemptFlowTest {

    private static final String STUDENT = "flow-student@test.com";
    private static final String TEACHER = "flow-teacher@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    private Subject subject;
    private com.project.models.Test test;
    private Question single;
    private Question multiple;

    @BeforeEach
    void createCourse() {
        Group group = persist(Group.builder().groupName("FLOW-1").build());
        persist(User.builder().email(STUDENT).password("-").fullName("Студент").role(Role.ROLE_STUDENT).group(group).build());
        User teacher = persist(User.builder().email(TEACHER).password("-").fullName("Преподаватель").role(Role.ROLE_TEACHER).build());
        subject = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED)
                .enrolledGroups(Set.of(group)).teachers(Set.of(teacher)).build());
        test = createTest(ContentStatus.PUBLISHED);
        single = createQuestion(test, 10, new SingleChoiceContent(List.of(
                new ChoiceOption("s1", "Верный", true), new ChoiceOption("s2", "Неверный", false))));
        multiple = createQuestion(test, 6, new MultipleChoiceContent(List.of(
                new ChoiceOption("m1", "TCP", true), new ChoiceOption("m2", "UDP", true),
                new ChoiceOption("m3", "HTTP", false)), true));
        sync();
    }

    @Test
    void scoresAnswersAndStoresThem() throws Exception {
        AttemptDto form = take();

        submit(form, "s1", "m1");

        TestAttempt attempt = attempt(form);
        assertThat(attempt.getIsCompleted()).isTrue();
        assertThat(attempt.getScore()).isEqualTo(13f);
        assertThat(attempt.getStudentAnswers()).extracting(StudentAnswer::getAnswer)
                .containsExactly(new ChoiceAnswer(List.of("s1")), new ChoiceAnswer(List.of("m1")));
    }

    @Test
    void resultIsShownOnlyToOwnerAfterFinish() throws Exception {
        AttemptDto form = take();
        String result = "/api/attempts/" + form.id() + "/result";
        mockMvc.perform(get(result).with(student())).andExpect(status().isNotFound());

        mockMvc.perform(post(result).with(student()).contentType(MediaType.APPLICATION_JSON).content(Answers.json()))
                .andExpect(status().isForbidden());
        submit(form, "s1", "m1");

        mockMvc.perform(get(result).with(student())).andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(13.0)).andExpect(jsonPath("$.testId").value(test.getId()))
                .andExpect(jsonPath("$.subjectId").value(subject.getId()));
        mockMvc.perform(get(result).with(teacher())).andExpect(status().isNotFound());
        openTest().andExpect(jsonPath("$.results.length()").value(1)).andExpect(jsonPath("$.results[0].score").value(13.0));
    }

    @Test
    void reopeningKeepsQuestionsAndOptionOrder() throws Exception {
        assertThat(take().questions()).isEqualTo(take().questions());
    }

    @Test
    void openingPagesDoesNotStartAttempt() throws Exception {
        openAttempt(test).andExpect(status().isConflict());
        openTest().andExpect(jsonPath("$.hasActiveAttempt").value(false));
        sync();

        assertThat(attempts()).isEmpty();
    }

    @Test
    void attemptLimitIsKept() throws Exception {
        change(target -> target.setMaxAttempts(1));

        submit(take(), "s1", "m1");

        start(test).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").isNotEmpty());
        openTest().andExpect(jsonPath("$.canTake").value(false));
        assertThat(attempts()).hasSize(1);
    }

    @Test
    void attemptStartedBeforeDeadlineIsAcceptedAfterIt() throws Exception {
        AttemptDto form = take();
        change(target -> target.setDeadline(LocalDateTime.now().minusMinutes(1)));

        openTest().andExpect(jsonPath("$.canTake").value(true));
        assertThat(take().id()).isEqualTo(form.id());
        submit(form, "s1", "m1");

        assertThat(attempt(form).getScore()).isEqualTo(13f);
        start(test).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").isNotEmpty());
        assertThat(attempts()).hasSize(1);
    }

    @Test
    void pageShowsTimeLeftByServerClock() throws Exception {
        assertThat(take().secondsLeft()).as("без лимита").isNull();
        change(target -> target.setTimeLimitMinutes(10));
        startedMinutesAgo(4);

        assertThat(take().secondsLeft()).isBetween(300L, 360L);
    }

    @Test
    void answersSentByTimerAreAccepted() throws Exception {
        change(target -> target.setTimeLimitMinutes(10));
        AttemptDto form = take();
        startedMinutesAgo(11);

        submit(form, "s1", "m1");

        assertThat(attempt(form).getScore()).isEqualTo(13f);
    }

    @Test
    void answersSentTooLateGiveNoPoints() throws Exception {
        change(target -> target.setTimeLimitMinutes(10));
        AttemptDto form = take();
        startedMinutesAgo(13);

        submit(form, "s1", "m1");

        assertThat(attempt(form).getScore()).isZero();
    }

    @Test
    void abandonedAttemptIsClosedAndCounted() throws Exception {
        change(target -> {
            target.setTimeLimitMinutes(10);
            target.setMaxAttempts(1);
        });
        AttemptDto form = take();
        startedMinutesAgo(60);

        start(test).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").isNotEmpty());
        openTest().andExpect(status().isOk())
                .andExpect(jsonPath("$.canTake").value(false)).andExpect(jsonPath("$.attemptsUsed").value(1));
        sync();

        TestAttempt closed = attempt(form);
        assertThat(closed.getIsCompleted()).isTrue();
        assertThat(closed.getScore()).isZero();
        assertThat(closed.getEndTime()).isEqualTo(closed.getStartTime().plusMinutes(10));
        assertThat(attempts()).hasSize(1);
        mockMvc.perform(get("/api/attempts/" + closed.getId() + "/result").with(student()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(0.0));
    }

    @Test
    void repeatedAndForeignAnswersGiveNoExtraPoints() throws Exception {
        com.project.models.Test other = createTest(ContentStatus.PUBLISHED);
        createQuestion(other, 50, new SingleChoiceContent(List.of(
                new ChoiceOption("x1", "Верный", true), new ChoiceOption("x2", "Неверный", false))));
        AttemptDto form = take();
        AttemptDto foreign = take(other);

        submit(form, choice(form, 0, "s1"), choice(form, 0, "s1"), choice(foreign, 0, "x1"));
        sync();

        assertThat(attempt(form).getScore()).isEqualTo(10f);
    }

    @Test
    void editingQuestionDoesNotChangeStartedAttempt() throws Exception {
        AttemptDto form = take();

        mockMvc.perform(post("/course-content/test/question-edit").with(csrf()).with(teacher())
                        .param("id", single.getId().toString())
                        .param("testId", test.getId().toString())
                        .param("text", "Новый текст").param("type", "SINGLE").param("points", "1")
                        .param("answers[0].text", "Другой").param("answers[0].correct", "true")
                        .param("answers[1].text", "Ещё один"))
                .andExpect(redirectedUrl("/course-content/test/questions?testId=" + test.getId()));
        sync();
        assertThat(em.find(Question.class, single.getId()).getText()).isEqualTo("Новый текст");

        assertThat(take().questions()).isEqualTo(form.questions());
        submit(form, "s1", "m1");
        assertThat(attempt(form).getScore()).isEqualTo(13f);
    }

    @Test
    void answeredQuestionCanBeDeleted() throws Exception {
        AttemptDto form = take();
        submit(form, "s1", "m1");

        mockMvc.perform(post("/course-content/test/question-delete").with(csrf()).with(teacher())
                        .param("id", single.getId().toString()))
                .andExpect(redirectedUrl("/course-content/test/questions?testId=" + test.getId()));
        sync();

        assertThat(em.find(Question.class, single.getId())).isNull();
        StudentAnswer answer = attempt(form).getStudentAnswers().getFirst();
        assertThat(answer.getQuestion()).isNull();
        assertThat(answer.getPointsScored()).isEqualTo(10f);
    }

    @Test
    void hiddenTestIsNotAvailableToStudentByLink() throws Exception {
        com.project.models.Test hidden = createTest(ContentStatus.HIDDEN);
        sync();

        for (String page : List.of("", "/attempt")) {
            mockMvc.perform(get("/api/tests/" + hidden.getId() + page).with(student())).andExpect(status().isForbidden());
        }
        start(hidden).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tests/" + hidden.getId()).with(teacher()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hidden").value(true));
    }

    @Test
    void questionRightsDoNotDependOnSubjectFromForm() throws Exception {
        Subject foreign = persist(Subject.builder().title("Чужой предмет").build());
        com.project.models.Test foreignTest = persist(com.project.models.Test.builder().title("Чужой").subject(foreign).build());
        Question question = createQuestion(foreignTest, 5, single.getContent());
        sync();

        for (String page : List.of("question-edit", "question-create")) {
            mockMvc.perform(post("/course-content/test/" + page).with(csrf()).with(teacher())
                            .param("id", question.getId().toString())
                            .param("testId", foreignTest.getId().toString())
                            .param("subjectId", subject.getId().toString())
                            .param("text", "Взлом").param("type", "OPEN").param("referenceAnswer", "-"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void createdSimpleQuestionsAreShownAndGraded() throws Exception {
        com.project.models.Test simple = createTest(ContentStatus.PUBLISHED);
        sync();
        create(simple, "TRUE_FALSE", "correctAnswer", "false");
        create(simple, "SHORT_ANSWER", "acceptedAnswers", "TCP\r\n\r\n Протокол TCP ");
        create(simple, "NUMERIC", "numericValue", "3,14", "numericTolerance", "0,01");

        for (Question question : questions(simple)) {
            mockMvc.perform(get("/course-content/test/question-edit").with(teacher()).param("id", question.getId().toString()))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/course-content/test/questions").with(teacher()).param("testId", simple.getId().toString()))
                .andExpect(status().isOk());

        AttemptDto form = take(simple);
        submit(form, text(form, 0, "false"), text(form, 1, "протокол tcp"), text(form, 2, "3.15"));
        sync();

        assertThat(attempt(form).getStudentAnswers()).extracting(StudentAnswer::getPointsScored).containsExactly(5f, 5f, 5f);
        assertThat(attempt(form).getStudentAnswers()).extracting(StudentAnswer::getContent).containsExactly(
                new TrueFalseContent(false),
                new ShortAnswerContent(List.of("TCP", "Протокол TCP"), false, false),
                new NumericContent(new BigDecimal("3.14"), new BigDecimal("0.01")));
    }

    @Test
    void createdMatchingAndOrderingAreShownAndGraded() throws Exception {
        com.project.models.Test target = createTest(ContentStatus.PUBLISHED);
        sync();
        create(target, "MATCHING", "partialCredit", "true",
                "pairs[0].left", "HTTP", "pairs[0].right", "80",
                "pairs[1].left", "HTTPS", "pairs[1].right", "443",
                "pairs[2].left", "", "pairs[2].right", "22");
        create(target, "ORDERING", "orderedItems", "SYN\r\nSYN-ACK\r\nACK");

        var matchingForm = (QuestionDto) mockMvc.perform(get("/course-content/test/question-edit").with(teacher())
                        .param("id", questions(target).getFirst().getId().toString()))
                .andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("questionDto");
        assertThat(matchingForm.getPairs()).extracting(MatchingPairDto::getLeft).containsExactly("HTTP", "HTTPS", "");
        assertThat(matchingForm.getPairs()).extracting(MatchingPairDto::getRight).containsExactly("80", "443", "22");

        AttemptDto form = take(target);
        AttemptQuestionDto matching = form.questions().getFirst();
        AttemptQuestionDto ordering = form.questions().getLast();
        submit(form,
                pairs(form, 0, Map.of(id(matching.items(), "HTTP"), id(matching.options(), "80"),
                        id(matching.items(), "HTTPS"), id(matching.options(), "22"), "extra", "x")),
                choice(form, 1, id(ordering.options(), "SYN"), id(ordering.options(), "SYN-ACK"), id(ordering.options(), "ACK")));
        sync();

        List<StudentAnswer> answers = attempt(form).getStudentAnswers();
        assertThat(answers).extracting(StudentAnswer::getPointsScored).containsExactly(2.5f, 5f);
        assertThat(((MatchingAnswer) answers.getFirst().getAnswer()).pairs()).hasSize(2);
    }

    @Test
    void forgivesTyposWhenTeacherAllows() throws Exception {
        com.project.models.Test target = createTest(ContentStatus.PUBLISHED);
        sync();
        create(target, "SHORT_ANSWER", "acceptedAnswers", "четвёртый", "forgiveTypos", "true");
        create(target, "SHORT_ANSWER", "acceptedAnswers", "четвёртый");

        mockMvc.perform(get("/course-content/test/question-edit").with(teacher())
                        .param("id", questions(target).getFirst().getId().toString()))
                .andExpect(model().attribute("questionDto", hasProperty("forgiveTypos", is(true))));
        AttemptDto form = take(target);
        submit(form, text(form, 0, "чотертый"), text(form, 1, "чотертый"));
        sync();

        assertThat(attempt(form).getStudentAnswers()).extracting(StudentAnswer::getPointsScored).containsExactly(5f, 0f);
    }

    /**
     * Вопросы, сохранённые до появления настройки, не содержат её в JSON.
     */
    @Test
    void readsQuestionsSavedWithoutTyposSetting() throws Exception {
        com.project.models.Test target = createTest(ContentStatus.PUBLISHED);
        sync();
        create(target, "SHORT_ANSWER", "acceptedAnswers", "TCP");
        create(target, "GAP_FILL", "gapText", "Протокол [[TCP]]");
        sync();
        int updated = em.createNativeQuery("update questions set content = content - 'forgiveTypos' where test_id = :id")
                .setParameter("id", target.getId())
                .executeUpdate();
        sync();

        assertThat(updated).isEqualTo(2);
        assertThat(questions(target)).extracting(Question::getContent).containsExactly(
                new ShortAnswerContent(List.of("TCP"), false, false),
                new GapFillContent(List.of("Протокол ", ""), List.of(List.of("TCP")), false, false, false));
    }

    @Test
    void importedQuestionsAreSavedInFileOrder() throws Exception {
        com.project.models.Test target = createTest(ContentStatus.PUBLISHED);
        sync();
        byte[] example = getClass().getResourceAsStream("/static/examples/questions.json").readAllBytes();

        importQuestions(target, example, teacher())
                .andExpect(redirectedUrl("/course-content/test/questions?testId=" + target.getId()));
        sync();

        assertThat(questions(target)).extracting(Question::getType).containsExactly(QuestionType.values());
        mockMvc.perform(get("/course-content/test/questions").with(teacher()).param("testId", target.getId().toString()))
                .andExpect(status().isOk());
        assertThat(take(target).questions()).hasSize(QuestionType.values().length);
    }

    @Test
    void importWithErrorSavesNothing() throws Exception {
        com.project.models.Test target = createTest(ContentStatus.PUBLISHED);
        sync();

        importQuestions(target, """
                {"version": 1, "questions": [
                  {"type": "TRUE_FALSE", "text": "Верный вопрос", "correct": true},
                  {"type": "OPEN", "text": "?", "<script>": 1}]}""".getBytes(StandardCharsets.UTF_8), teacher())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Вопрос 2: неизвестное поле «&lt;script&gt;»")));
        sync();

        assertThat(questions(target)).isEmpty();
    }

    @Test
    void foreignTeacherAndStudentCannotImport() throws Exception {
        com.project.models.Test target = createTest(ContentStatus.PUBLISHED);
        persist(User.builder().email("foreign@test.com").password("-").fullName("Чужой").role(Role.ROLE_TEACHER).build());
        sync();
        byte[] example = getClass().getResourceAsStream("/static/examples/questions.json").readAllBytes();
        var foreign = user("foreign@test.com").authorities(new SimpleGrantedAuthority(Role.ROLE_TEACHER.name()));

        importQuestions(target, example, foreign).andExpect(status().isForbidden());
        mockMvc.perform(get("/course-content/test/question-import").with(foreign).param("testId", target.getId().toString()))
                .andExpect(status().isForbidden());
        importQuestions(target, example, student());
        sync();

        assertThat(questions(target)).isEmpty();
    }

    @Test
    void createdGapFillIsShownAndGraded() throws Exception {
        com.project.models.Test target = createTest(ContentStatus.PUBLISHED);
        sync();
        create(target, "GAP_FILL", "partialCredit", "true", "gapText", "<b>Порт</b> [[80]] у [[HTTP|http]]");

        mockMvc.perform(get("/course-content/test/question-edit").with(teacher())
                        .param("id", questions(target).getFirst().getId().toString()))
                .andExpect(content().string(containsString("[[80]] у [[HTTP|http]]")));
        AttemptDto form = take(target);
        assertThat(form.questions().getFirst().fragments()).containsExactly("<b>Порт</b> ", " у ", "");
        submit(form, gaps(form, 0, "", "HTTP", "лишний"));
        sync();

        StudentAnswer answer = attempt(form).getStudentAnswers().getFirst();
        assertThat(answer.getPointsScored()).isEqualTo(2.5f);
        assertThat(answer.getAnswer()).isEqualTo(new GapFillAnswer(List.of("", "HTTP")));
    }

    @Test
    void incorrectNumberReturnsFormWithEnteredValue() throws Exception {
        mockMvc.perform(post("/course-content/test/question-create").with(csrf()).with(teacher())
                        .param("testId", test.getId().toString())
                        .param("text", "Вопрос").param("type", "NUMERIC").param("numericValue", "три"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Укажите верный ответ числом")))
                .andExpect(content().string(containsString("value=\"три\"")));
    }

    private ResultActions importQuestions(com.project.models.Test target, byte[] json, RequestPostProcessor user) throws Exception {
        return mockMvc.perform(multipart("/course-content/test/question-import")
                .file(new MockMultipartFile("file", "questions.json", "application/json", json))
                .param("testId", target.getId().toString())
                .with(csrf()).with(user));
    }

    private static String id(List<OptionDto> options, String text) {
        return options.stream().filter(option -> option.text().equals(text)).findFirst().orElseThrow().id();
    }

    private void create(com.project.models.Test target, String type, String... fields) throws Exception {
        var request = post("/course-content/test/question-create").with(csrf()).with(teacher())
                .param("testId", target.getId().toString())
                .param("text", "Вопрос").param("type", type).param("points", "5");
        for (int i = 0; i < fields.length; i += 2) {
            request.param(fields[i], fields[i + 1]);
        }
        mockMvc.perform(request).andExpect(redirectedUrl("/course-content/test/questions?testId=" + target.getId()));
        sync();
    }

    private List<Question> questions(com.project.models.Test target) {
        return List.copyOf(em.find(com.project.models.Test.class, target.getId()).getQuestions());
    }

    private AttemptDto take() throws Exception {
        return take(test);
    }

    private AttemptDto take(com.project.models.Test target) throws Exception {
        start(target).andExpect(status().isNoContent());
        AttemptDto attempt = Answers.read(openAttempt(target).andExpect(status().isOk()).andReturn(), AttemptDto.class);
        sync();
        return attempt;
    }

    private ResultActions start(com.project.models.Test target) throws Exception {
        ResultActions result = mockMvc.perform(
                post("/api/tests/" + target.getId() + "/attempt").with(csrf()).with(student()));
        sync();
        return result;
    }

    private ResultActions openAttempt(com.project.models.Test target) throws Exception {
        return mockMvc.perform(get("/api/tests/" + target.getId() + "/attempt").with(student()));
    }

    /**
     * Отвечает на первые вопросы: по одному варианту на вопрос.
     */
    private void submit(AttemptDto form, String... optionIds) throws Exception {
        submit(form, IntStream.range(0, optionIds.length).mapToObj(i -> choice(form, i, optionIds[i])).toArray(AnswerDto[]::new));
    }

    private void submit(AttemptDto form, AnswerDto... answers) throws Exception {
        mockMvc.perform(post("/api/attempts/" + form.id() + "/result").with(csrf()).with(student())
                        .contentType(MediaType.APPLICATION_JSON).content(Answers.json(answers)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(form.id()));
        sync();
    }

    private ResultActions openTest() throws Exception {
        return mockMvc.perform(get("/api/tests/" + test.getId()).with(student()));
    }

    private void change(Consumer<com.project.models.Test> change) {
        change.accept(em.find(com.project.models.Test.class, test.getId()));
        sync();
    }

    private void startedMinutesAgo(int minutes) {
        attempts().forEach(attempt -> attempt.setStartTime(LocalDateTime.now().minusMinutes(minutes)));
        sync();
    }

    private List<TestAttempt> attempts() {
        return em.createQuery("from TestAttempt", TestAttempt.class).getResultList();
    }

    private TestAttempt attempt(AttemptDto form) {
        return em.find(TestAttempt.class, form.id());
    }

    private com.project.models.Test createTest(ContentStatus status) {
        com.project.models.Test created =
                persist(com.project.models.Test.builder().title("Протоколы").subject(subject).status(status).build());
        sectionService.placeItem(subject, null, CourseItemType.TEST, created.getId());
        return created;
    }

    private Question createQuestion(com.project.models.Test target, int points, QuestionContent content) {
        return persist(Question.builder().test(target).text("Вопрос").points(points).content(content).build());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    /**
     * Записывает изменения и забывает сущности, чтобы дальше данные читались из БД.
     */
    private void sync() {
        em.flush();
        em.clear();
    }

    private static RequestPostProcessor student() {
        return user(STUDENT).authorities(new SimpleGrantedAuthority(Role.ROLE_STUDENT.name()));
    }

    private static RequestPostProcessor teacher() {
        return user(TEACHER).authorities(new SimpleGrantedAuthority(Role.ROLE_TEACHER.name()));
    }
}
