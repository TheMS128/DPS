package com.project.controllers.subject;

import com.jayway.jsonpath.JsonPath;
import com.project.dto.api.AnswerDto;
import com.project.dto.api.AttemptDto;
import com.project.dto.api.AttemptQuestionDto;
import com.project.dto.api.OptionDto;
import com.project.models.Group;
import com.project.models.Question;
import com.project.models.StudentAnswer;
import com.project.models.Subject;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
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
import com.project.services.coursecontent.CourseSectionService;
import com.project.services.subject.ExpiredAttemptJob;
import com.project.services.subject.SubjectTestService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.project.controllers.subject.Answers.choice;
import static com.project.controllers.subject.Answers.gaps;
import static com.project.controllers.subject.Answers.pairs;
import static com.project.controllers.subject.Answers.text;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Сохранение ответов по ходу попытки: что возвращается на страницу и что оценивается, если тест не завершили.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AnswerSavingTest {

    private static final String STUDENT = "saving-student@test.com";
    private static final String STRANGER = "saving-stranger@test.com";
    private static final int LIMIT = 10;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    @Autowired
    private ExpiredAttemptJob job;

    @Autowired
    private SubjectTestService testService;

    private com.project.models.Test test;

    @BeforeEach
    void createTest() {
        Group group = persist(Group.builder().groupName("SAVE-1").build());
        for (String email : List.of(STUDENT, STRANGER)) {
            persist(User.builder().email(email).password("-").fullName("Студент").role(Role.ROLE_STUDENT).group(group).build());
        }
        Subject subject = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED).enrolledGroups(Set.of(group)).build());
        test = persist(com.project.models.Test.builder().title("Протоколы").subject(subject).status(ContentStatus.PUBLISHED)
                .timeLimitMinutes(LIMIT).build());
        sectionService.placeItem(subject, null, CourseItemType.TEST, test.getId());
    }

    @Test
    void savedAnswersReturnToPage() throws Exception {
        List<TextItem> steps = items("SYN", "SYN-ACK", "ACK");
        question(singleChoice());
        question(new MultipleChoiceContent(List.of(new ChoiceOption("m1", "TCP", true), new ChoiceOption("m2", "UDP", true)), true));
        question(new TrueFalseContent(true));
        question(new ShortAnswerContent(List.of("TCP"), false, false));
        question(new MatchingContent(items("HTTP", "SSH"), items("80", "22"), Map.of("HTTP", "80", "SSH", "22"), true));
        question(new OrderingContent(steps, List.of(), true));
        question(new GapFillContent(List.of("Порт ", " у ", ""), List.of(List.of("80"), List.of("HTTP")), false, false, true));
        question(new OpenContent("Эталон"));

        AttemptDto form = take();
        save(form, STUDENT, choice(form, 0, "s2"), choice(form, 1, "m1", "m2"), text(form, 2, "false"),
                text(form, 3, "<b>\"udp\""), pairs(form, 4, Map.of("SSH", "80", "extra", "x")), choice(form, 5, "ACK", "нет такого"),
                gaps(form, 6, "", "FTP"), text(form, 7, "Первая строка\nвторая"))
                .andExpect(status().isNoContent());

        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(
                new ChoiceAnswer(List.of("s2")), new ChoiceAnswer(List.of("m1", "m2")), new TrueFalseAnswer(false),
                new TextAnswer("<b>\"udp\""), new MatchingAnswer(Map.of("SSH", "80")),
                new ChoiceAnswer(List.of("ACK", "нет такого")), new GapFillAnswer(List.of("", "FTP")),
                new TextAnswer("Первая строка\nвторая"));
        assertThat(answers(form)).extracting(StudentAnswer::getPointsScored).containsOnlyNulls();

        List<AttemptQuestionDto> questions = take().questions();
        assertThat(questions).extracting(AttemptQuestionDto::saved).containsExactly(
                choice(form, 0, "s2"), choice(form, 1, "m1", "m2"), text(form, 2, "false"), text(form, 3, "<b>\"udp\""),
                pairs(form, 4, Map.of("SSH", "80")), choice(form, 5, "ACK", "нет такого"),
                gaps(form, 6, "", "FTP"), text(form, 7, "Первая строка\nвторая"));
        assertThat(questions.get(5).options()).extracting(OptionDto::id)
                .startsWith("ACK").containsExactlyInAnyOrder("SYN", "SYN-ACK", "ACK");
    }

    /**
     * Студент видит ответ сервера целиком, поэтому лишних полей в нём быть не должно.
     */
    @Test
    void questionsDoNotRevealCorrectAnswers() throws Exception {
        List<TextItem> steps = items("SYN", "SYN-ACK", "ACK");
        question(singleChoice());
        question(new TrueFalseContent(true));
        question(new ShortAnswerContent(List.of("секрет"), false, false));
        question(new NumericContent(new BigDecimal("42.5"), BigDecimal.ONE));
        question(new MatchingContent(items("HTTP"), items("80"), Map.of("HTTP", "80"), true));
        question(new OrderingContent(steps, List.of(), true));
        question(new GapFillContent(List.of("Порт ", ""), List.of(List.of("секрет")), false, false, true));
        question(new OpenContent("секрет"));
        take();

        String body = openAttempt().andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).contains("Неверный").doesNotContain("секрет", "42.5", "orrect", "tolerance");
        Set<String> fields = JsonPath.<List<Map<String, Object>>>read(body, "$.questions").stream()
                .flatMap(question -> question.keySet().stream()).collect(Collectors.toSet());
        assertThat(fields).containsExactlyInAnyOrder(
                "answerId", "text", "type", "points", "options", "items", "fragments", "saved");
    }

    @Test
    void malformedAnswersAreRejected() throws Exception {
        question(singleChoice());
        AttemptDto form = take();

        for (String body : List.of("{}", "{\"answers\": [null]}", "{\"answers\": [{\"selectedOptionIds\": [null]}]}")) {
            mockMvc.perform(patch("/api/attempts/" + form.id() + "/answers").with(csrf()).with(student(STUDENT))
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        mockMvc.perform(patch("/api/attempts/" + form.id() + "/answers").with(csrf()).with(student(STUDENT))
                        .contentType(MediaType.APPLICATION_JSON).content(new byte[2 * 1024 * 1024 + 1]))
                .andExpect(status().isContentTooLarge());
    }

    @Test
    void onlySentQuestionsChange() throws Exception {
        question(singleChoice());
        question(singleChoice());
        AttemptDto form = take();
        save(form, STUDENT, choice(form, 0, "s1"), choice(form, 1, "s1"));

        save(form, STUDENT, text(form, 1, "")).andExpect(status().isNoContent());

        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(new ChoiceAnswer(List.of("s1")), null);
        assertThat(attempt(form).getIsCompleted()).isFalse();
    }

    @Test
    void savedAnswersAreGradedWhenTimeIsOver() throws Exception {
        question(singleChoice());
        question(singleChoice());
        AttemptDto form = take();
        save(form, STUDENT, choice(form, 0, "s1"));
        startedMinutesAgo(form, 60);

        mockMvc.perform(get("/api/tests/" + test.getId()).with(student(STUDENT)))
                .andExpect(status().isOk());
        sync();

        TestAttempt closed = attempt(form);
        assertThat(closed.getIsCompleted()).isTrue();
        assertThat(closed.getScore()).isEqualTo(5f);
        assertThat(closed.getEndTime()).isEqualTo(closed.getStartTime().plusMinutes(LIMIT));
    }

    @Test
    void jobClosesExpiredAttemptWithoutStudent() throws Exception {
        question(singleChoice());
        question(singleChoice());
        AttemptDto form = take();
        save(form, STUDENT, choice(form, 0, "s1"));
        startedMinutesAgo(form, LIMIT + 3);

        runJob();

        TestAttempt closed = attempt(form);
        assertThat(closed.getIsCompleted()).isTrue();
        assertThat(closed.getScore()).isEqualTo(5f);
        assertThat(closed.getEndTime()).isEqualTo(closed.getStartTime().plusMinutes(LIMIT));
    }

    @Test
    void jobKeepsAttemptsThatCanStillBeSent() throws Exception {
        question(singleChoice());
        AttemptDto form = take();
        startedMinutesAgo(form, LIMIT + 1);
        runJob();
        assertThat(attempt(form).getIsCompleted()).as("страница ещё может отправить ответы").isFalse();

        startedMinutesAgo(form, 60);
        attempt(form).getStudent().setRole(Role.ROLE_TEACHER);
        runJob();
        assertThat(attempt(form).getIsCompleted()).as("преподаватель не ограничен временем").isFalse();

        attempt(form).getStudent().setRole(Role.ROLE_STUDENT);
        attempt(form).getTest().setTimeLimitMinutes(null);
        runJob();
        assertThat(attempt(form).getIsCompleted()).as("лимита нет").isFalse();
    }

    @Test
    void jobDoesNotChangeAttemptSentMeanwhile() throws Exception {
        question(singleChoice());
        AttemptDto form = take();
        submit(form, STUDENT, choice(form, 0, "s1"));
        startedMinutesAgo(form, 60);
        LocalDateTime sent = attempt(form).getEndTime();

        testService.closeExpiredAttempt(new SubjectTestService.ExpiredAttempt(form.id(), STUDENT));
        sync();

        assertThat(attempt(form).getEndTime()).isEqualTo(sent);
    }

    @Test
    void lateAnswersAreIgnoredButSavedOnesAreGraded() throws Exception {
        question(singleChoice());
        question(singleChoice());
        AttemptDto form = take();
        save(form, STUDENT, choice(form, 0, "s1"));
        startedMinutesAgo(form, LIMIT + 3);

        save(form, STUDENT, choice(form, 1, "s1")).andExpect(status().isConflict());
        submit(form, STUDENT, choice(form, 0, "s2"), choice(form, 1, "s1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(5.0));

        assertThat(attempt(form).getScore()).isEqualTo(5f);
        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(new ChoiceAnswer(List.of("s1")), null);
    }

    @Test
    void completedAttemptDoesNotChange() throws Exception {
        question(singleChoice());
        AttemptDto form = take();
        submit(form, STUDENT, choice(form, 0, "s2"));

        save(form, STUDENT, choice(form, 0, "s1")).andExpect(status().isConflict());

        assertThat(attempt(form).getScore()).isZero();
        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(new ChoiceAnswer(List.of("s2")));
    }

    @Test
    void strangerCannotChangeAnswers() throws Exception {
        question(singleChoice());
        AttemptDto form = take();
        save(form, STUDENT, choice(form, 0, "s1"));

        save(form, STRANGER, choice(form, 0, "s2")).andExpect(status().isNotFound());

        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(new ChoiceAnswer(List.of("s1")));
    }

    private void runJob() {
        sync();
        job.closeExpiredAttempts();
        sync();
    }

    private ResultActions save(AttemptDto form, String email, AnswerDto... answers) throws Exception {
        return send(patch("/api/attempts/" + form.id() + "/answers"), email, answers);
    }

    private ResultActions submit(AttemptDto form, String email, AnswerDto... answers) throws Exception {
        return send(post("/api/attempts/" + form.id() + "/result"), email, answers);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String email, AnswerDto... answers) throws Exception {
        ResultActions result = mockMvc.perform(request.with(csrf()).with(student(email))
                .contentType(MediaType.APPLICATION_JSON).content(Answers.json(answers)));
        sync();
        return result;
    }

    private AttemptDto take() throws Exception {
        sync();
        mockMvc.perform(post("/api/tests/" + test.getId() + "/attempt").with(csrf()).with(student(STUDENT)))
                .andExpect(status().isNoContent());
        sync();
        return Answers.read(openAttempt().andReturn(), AttemptDto.class);
    }

    private ResultActions openAttempt() throws Exception {
        ResultActions result = mockMvc.perform(get("/api/tests/" + test.getId() + "/attempt").with(student(STUDENT)))
                .andExpect(status().isOk());
        sync();
        return result;
    }

    private void startedMinutesAgo(AttemptDto form, int minutes) {
        attempt(form).setStartTime(LocalDateTime.now().minusMinutes(minutes));
        sync();
    }

    private TestAttempt attempt(AttemptDto form) {
        return em.find(TestAttempt.class, form.id());
    }

    private List<StudentAnswer> answers(AttemptDto form) {
        return attempt(form).getStudentAnswers();
    }

    private static SingleChoiceContent singleChoice() {
        return new SingleChoiceContent(List.of(new ChoiceOption("s1", "Верный", true), new ChoiceOption("s2", "Неверный", false)));
    }

    private static List<TextItem> items(String... texts) {
        return List.of(texts).stream().map(text -> new TextItem(text, text)).toList();
    }

    private void question(QuestionContent content) {
        persist(Question.builder().test(test).text("Вопрос").points(5).content(content).build());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    private void sync() {
        em.flush();
        em.clear();
    }

    private static RequestPostProcessor student(String email) {
        return user(email).authorities(new SimpleGrantedAuthority(Role.ROLE_STUDENT.name()));
    }
}
