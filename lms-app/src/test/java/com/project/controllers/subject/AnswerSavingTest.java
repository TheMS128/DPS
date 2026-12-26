package com.project.controllers.subject;

import com.project.dto.course.tests.AnswerOptionTakeDto;
import com.project.dto.course.tests.QuestionTakeDto;
import com.project.dto.course.tests.TakeTestDto;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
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
        question(choice());
        question(new MultipleChoiceContent(List.of(new ChoiceOption("m1", "TCP", true), new ChoiceOption("m2", "UDP", true)), true));
        question(new TrueFalseContent(true));
        question(new ShortAnswerContent(List.of("TCP"), false, false));
        question(new MatchingContent(items("HTTP", "SSH"), items("80", "22"), Map.of("HTTP", "80", "SSH", "22"), true));
        question(new OrderingContent(steps, List.of(), true));
        question(new GapFillContent(List.of("Порт ", " у ", ""), List.of(List.of("80"), List.of("HTTP")), false, false, true));
        question(new OpenContent("Эталон"));

        TakeTestDto form = take();
        save(form, STUDENT, "[0].selectedOptionIds", "s2", "[1].selectedOptionIds", "m1", "[1].selectedOptionIds", "m2",
                "[2].textAnswer", "false", "[3].textAnswer", "<b>\"udp\"",
                "[4].pairs[SSH]", "80", "[5].selectedOptionIds", "ACK", "[5].selectedOptionIds", "нет такого",
                "[6].gaps[1]", "FTP", "[7].textAnswer", "Первая строка\nвторая")
                .andExpect(status().isNoContent());

        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(
                new ChoiceAnswer(List.of("s2")), new ChoiceAnswer(List.of("m1", "m2")), new TrueFalseAnswer(false),
                new TextAnswer("<b>\"udp\""), new MatchingAnswer(Map.of("SSH", "80")),
                new ChoiceAnswer(List.of("ACK", "нет такого")), new GapFillAnswer(List.of("", "FTP")),
                new TextAnswer("Первая строка\nвторая"));
        assertThat(answers(form)).extracting(StudentAnswer::getPointsScored).containsOnlyNulls();

        String page = page();
        assertThat(tag(page, "value=\"s2\"")).contains("checked");
        assertThat(tag(page, "value=\"s1\"")).doesNotContain("checked");
        assertThat(tag(page, "value=\"m1\"")).contains("checked");
        assertThat(tag(page, "value=\"m2\"")).contains("checked");
        assertThat(tag(page, "value=\"false\"")).contains("checked");
        assertThat(tag(page, "value=\"true\"")).doesNotContain("checked");
        assertThat(tag(page, "answers[3].textAnswer")).contains("value=\"&lt;b&gt;&quot;udp&quot;\"");
        assertThat(tag(page, "<option value=\"80\"", page.indexOf("answers[4].pairs[SSH]"))).contains("selected");
        assertThat(tag(page, "answers[6].gaps[1]")).contains("value=\"FTP\"");
        assertThat(page).contains(">Первая строка\nвторая</textarea>");
        assertThat(take().getQuestions().get(5).getOptions()).extracting(AnswerOptionTakeDto::getId)
                .startsWith("ACK").containsExactlyInAnyOrder("SYN", "SYN-ACK", "ACK");
    }

    @Test
    void onlySentQuestionsChange() throws Exception {
        question(choice());
        question(choice());
        TakeTestDto form = take();
        save(form, STUDENT, "[0].selectedOptionIds", "s1", "[1].selectedOptionIds", "s1");

        save(form, STUDENT, "[1].textAnswer", "").andExpect(status().isNoContent());

        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(new ChoiceAnswer(List.of("s1")), null);
        assertThat(attempt(form).getIsCompleted()).isFalse();
    }

    @Test
    void savedAnswersAreGradedWhenTimeIsOver() throws Exception {
        question(choice());
        question(choice());
        TakeTestDto form = take();
        save(form, STUDENT, "[0].selectedOptionIds", "s1");
        startedMinutesAgo(form, 60);

        mockMvc.perform(get("/subjects/start-test").with(student(STUDENT)).param("testId", test.getId().toString()))
                .andExpect(status().isOk());
        sync();

        TestAttempt closed = attempt(form);
        assertThat(closed.getIsCompleted()).isTrue();
        assertThat(closed.getScore()).isEqualTo(5f);
        assertThat(closed.getEndTime()).isEqualTo(closed.getStartTime().plusMinutes(LIMIT));
    }

    @Test
    void jobClosesExpiredAttemptWithoutStudent() throws Exception {
        question(choice());
        question(choice());
        TakeTestDto form = take();
        save(form, STUDENT, "[0].selectedOptionIds", "s1");
        startedMinutesAgo(form, LIMIT + 3);

        runJob();

        TestAttempt closed = attempt(form);
        assertThat(closed.getIsCompleted()).isTrue();
        assertThat(closed.getScore()).isEqualTo(5f);
        assertThat(closed.getEndTime()).isEqualTo(closed.getStartTime().plusMinutes(LIMIT));
    }

    @Test
    void jobKeepsAttemptsThatCanStillBeSent() throws Exception {
        question(choice());
        TakeTestDto form = take();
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
        question(choice());
        TakeTestDto form = take();
        send("/subjects/submit-test", form, STUDENT, "[0].selectedOptionIds", "s1");
        startedMinutesAgo(form, 60);
        LocalDateTime sent = attempt(form).getEndTime();

        testService.closeExpiredAttempt(new SubjectTestService.ExpiredAttempt(form.getTestAttemptId(), STUDENT));
        sync();

        assertThat(attempt(form).getEndTime()).isEqualTo(sent);
    }

    @Test
    void lateAnswersAreIgnoredButSavedOnesAreGraded() throws Exception {
        question(choice());
        question(choice());
        TakeTestDto form = take();
        save(form, STUDENT, "[0].selectedOptionIds", "s1");
        startedMinutesAgo(form, LIMIT + 3);

        save(form, STUDENT, "[1].selectedOptionIds", "s1").andExpect(status().isConflict());
        send("/subjects/submit-test", form, STUDENT, "[0].selectedOptionIds", "s2", "[1].selectedOptionIds", "s1")
                .andExpect(redirectedUrl("/subjects/test-result?attemptId=" + form.getTestAttemptId()));

        assertThat(attempt(form).getScore()).isEqualTo(5f);
        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(new ChoiceAnswer(List.of("s1")), null);
    }

    @Test
    void completedAttemptDoesNotChange() throws Exception {
        question(choice());
        TakeTestDto form = take();
        send("/subjects/submit-test", form, STUDENT, "[0].selectedOptionIds", "s2");

        save(form, STUDENT, "[0].selectedOptionIds", "s1").andExpect(status().isConflict());

        assertThat(attempt(form).getScore()).isZero();
        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(new ChoiceAnswer(List.of("s2")));
    }

    @Test
    void strangerCannotChangeAnswers() throws Exception {
        question(choice());
        TakeTestDto form = take();
        save(form, STUDENT, "[0].selectedOptionIds", "s1");

        save(form, STRANGER, "[0].selectedOptionIds", "s2").andExpect(status().isNotFound());

        assertThat(answers(form)).extracting(StudentAnswer::getAnswer).containsExactly(new ChoiceAnswer(List.of("s1")));
    }

    private void runJob() {
        sync();
        job.closeExpiredAttempts();
        sync();
    }

    private ResultActions save(TakeTestDto form, String email, String... fields) throws Exception {
        return send("/subjects/save-answers", form, email, fields);
    }

    /**
     * Поля задаются парами «имя после answers» и «значение»; id вопроса добавляется по номеру из имени.
     */
    private ResultActions send(String url, TakeTestDto form, String email, String... fields) throws Exception {
        var request = post(url).with(csrf()).with(student(email)).param("testAttemptId", form.getTestAttemptId().toString());
        for (int i = 0; i < fields.length; i += 2) {
            int index = Character.digit(fields[i].charAt(1), 10);
            QuestionTakeDto question = form.getQuestions().get(index);
            request.param("answers" + fields[i], fields[i + 1]);
            request.param("answers[" + index + "].answerId", question.getAnswerId().toString());
        }
        ResultActions result = mockMvc.perform(request);
        sync();
        return result;
    }

    private TakeTestDto take() throws Exception {
        sync();
        mockMvc.perform(post("/subjects/start-test").with(csrf()).with(student(STUDENT)).param("testId", test.getId().toString()));
        sync();
        return (TakeTestDto) openPage().andReturn().getModelAndView().getModel().get("takeTestDto");
    }

    private String page() throws Exception {
        String page = openPage().andReturn().getResponse().getContentAsString();
        sync();
        return page;
    }

    private ResultActions openPage() throws Exception {
        return mockMvc.perform(get("/subjects/take-test").with(student(STUDENT)).param("testId", test.getId().toString()))
                .andExpect(status().isOk());
    }

    private static String tag(String page, String part) {
        return tag(page, part, 0);
    }

    /**
     * Находит тег, в котором встречается указанный текст.
     */
    private static String tag(String page, String part, int from) {
        int found = page.indexOf(part, from);
        assertThat(found).as(part).isNotNegative();
        return page.substring(page.lastIndexOf('<', found), page.indexOf('>', found));
    }

    private void startedMinutesAgo(TakeTestDto form, int minutes) {
        attempt(form).setStartTime(LocalDateTime.now().minusMinutes(minutes));
        sync();
    }

    private TestAttempt attempt(TakeTestDto form) {
        return em.find(TestAttempt.class, form.getTestAttemptId());
    }

    private List<StudentAnswer> answers(TakeTestDto form) {
        return attempt(form).getStudentAnswers();
    }

    private static SingleChoiceContent choice() {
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
