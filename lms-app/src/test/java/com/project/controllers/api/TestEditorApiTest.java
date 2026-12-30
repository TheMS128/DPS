package com.project.controllers.api;

import com.jayway.jsonpath.JsonPath;
import com.project.models.Question;
import com.project.models.Subject;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.models.question.TrueFalseContent;
import com.project.services.coursecontent.CourseSectionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Тесты и вопросы через API меняет только преподаватель предмета или администратор.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TestEditorApiTest {

    private static final String OWNER = "test-api-owner@test.com";
    private static final String STRANGER = "test-api-stranger@test.com";
    private static final String ADMIN = "test-api-admin@test.com";
    private static final String STUDENT = "test-api-student@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    private Subject subject;
    private User student;

    @BeforeEach
    void createSubject() {
        createUser(ADMIN, Role.ROLE_ADMIN);
        createUser(STRANGER, Role.ROLE_TEACHER);
        student = createUser(STUDENT, Role.ROLE_STUDENT);
        subject = Subject.builder().title("Базы данных").teachers(Set.of(createUser(OWNER, Role.ROLE_TEACHER))).build();
        em.persist(subject);
        sectionService.createDefaultSections(subject);
        sync();
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void ownerAndAdminCreateHiddenTest(String email) throws Exception {
        String deadline = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString();

        send("POST", "/api/subjects/" + subject.getId() + "/tests", testForm(" Индексы ", deadline, false), email)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Индексы"))
                .andExpect(jsonPath("$.deadline").value(deadline))
                .andExpect(jsonPath("$.timeLimitMinutes").value(20))
                .andExpect(jsonPath("$.maxAttempts", nullValue()))
                .andExpect(jsonPath("$.mandatory").value(true))
                .andExpect(jsonPath("$.published").value(false))
                .andExpect(jsonPath("$.problems", hasSize(1)))
                .andExpect(jsonPath("$.questions", empty()));
    }

    @ParameterizedTest
    @ValueSource(strings = {STRANGER, STUDENT})
    void othersAreDenied(String email) throws Exception {
        Long testId = createTest();
        Long questionId = addQuestion(testId);
        String test = "/api/tests/" + testId;
        String question = "/api/questions/" + questionId;

        send("POST", "/api/subjects/" + subject.getId() + "/tests", testForm("Чужой", null, false), email)
                .andExpect(status().isForbidden());
        send("GET", test + "/settings", null, email).andExpect(status().isForbidden());
        send("PUT", test + "/settings", testForm("Чужой", null, false), email).andExpect(status().isForbidden());
        send("DELETE", test, null, email).andExpect(status().isForbidden());
        send("POST", test + "/questions", TRUE_FALSE, email).andExpect(status().isForbidden());
        send("GET", question, null, email).andExpect(status().isForbidden());
        send("PUT", question, TRUE_FALSE, email).andExpect(status().isForbidden());
        send("DELETE", question, null, email).andExpect(status().isForbidden());

        assertThat(em.find(com.project.models.Test.class, testId).getTitle()).isEqualTo("Тест");
        assertThat(em.find(Question.class, questionId)).isNotNull();
    }

    @ParameterizedTest
    @CsvSource({"'', 20, 1, название", "Тест, 0, 1, времени", "Тест, 20, -1, попыток"})
    void badSettingsAreRejected(String title, int limit, int attempts, String word) throws Exception {
        send("PUT", "/api/tests/" + createTest() + "/settings", """
                {"title": "%s", "timeLimitMinutes": %d, "maxAttempts": %d, "mandatory": true, "published": false}
                """.formatted(title, limit, attempts), OWNER)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString(word)));
    }

    @Test
    void emptyTestIsNotPublished() throws Exception {
        send("POST", "/api/subjects/" + subject.getId() + "/tests", testForm("Тест", null, true), OWNER)
                .andExpect(status().isConflict());

        Long testId = createTest();
        save(testId, testForm("Тест", null, true)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("без вопросов")));
        assertThat(em.find(com.project.models.Test.class, testId).getStatus()).isEqualTo(ContentStatus.HIDDEN);
    }

    @Test
    void readyTestIsPublishedAndMoved() throws Exception {
        Long testId = createTest();
        addQuestion(testId);
        Long section = em.createQuery("select max(id) from CourseSection where subject.id = :id", Long.class)
                .setParameter("id", subject.getId()).getSingleResult();

        save(testId, testForm("Индексы", null, true).replace("{", "{\"sectionId\": " + section + ", "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.problems", empty()))
                .andExpect(jsonPath("$.sectionId").value(section))
                .andExpect(jsonPath("$.questions[0].type").value("TRUE_FALSE"))
                .andExpect(jsonPath("$.questions[0].points").value(5));
    }

    /**
     * Срок должен быть не ближе суток, но проверяется новый срок из формы, а прежний у открытого теста не мешает правкам.
     */
    @Test
    void deadlineIsCheckedOnlyWhenItChanges() throws Exception {
        Long testId = createTest();
        addQuestion(testId);
        Instant soon = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);

        save(testId, testForm("Тест", soon.toString(), true)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("24 часа")));

        com.project.models.Test test = em.find(com.project.models.Test.class, testId);
        test.setDeadline(LocalDateTime.ofInstant(soon, ZoneId.systemDefault()));
        test.setStatus(ContentStatus.PUBLISHED);
        sync();
        save(testId, testForm("Исправлено", soon.toString(), true)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Исправлено"));
        save(testId, testForm("Тест", soon.plusSeconds(60).toString(), true)).andExpect(status().isConflict());
    }

    @Test
    void testWithAttemptsIsNotDeleted() throws Exception {
        Long testId = createTest();
        addQuestion(testId);
        TestAttempt attempt = TestAttempt.builder().test(em.find(com.project.models.Test.class, testId))
                .student(em.find(User.class, student.getId())).startTime(LocalDateTime.now()).isCompleted(false).build();
        em.persist(attempt);
        sync();

        send("DELETE", "/api/tests/" + testId, null, OWNER).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("скрыть")));
        assertThat(em.find(com.project.models.Test.class, testId)).isNotNull();

        em.remove(em.find(TestAttempt.class, attempt.getId()));
        sync();
        send("DELETE", "/api/tests/" + testId, null, OWNER).andExpect(status().isNoContent());
        assertThat(em.find(com.project.models.Test.class, testId)).isNull();
        send("GET", "/api/tests/" + testId + "/settings", null, OWNER).andExpect(status().isNotFound());
    }

    /**
     * Вопрос каждого вида возвращается в форму таким, каким его сохранили.
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "'type': 'SINGLE', 'options': [{'text': 'а', 'correct': true}, {'text': 'б', 'correct': false}]",
            "'type': 'MULTIPLE', 'partialCredit': true, 'options': [{'text': 'а', 'correct': true}, {'text': 'б', 'correct': true}]",
            "'type': 'TRUE_FALSE', 'correctAnswer': false",
            "'type': 'SHORT_ANSWER', 'acceptedAnswers': 'SQL\\nэскуэль', 'caseSensitive': true",
            "'type': 'NUMERIC', 'numericValue': '3,14', 'numericTolerance': '0,01'",
            "'type': 'MATCHING', 'pairs': [{'left': 'а', 'right': '1'}, {'left': 'б', 'right': '2'}, {'left': '', 'right': '3'}]",
            "'type': 'ORDERING', 'orderedItems': 'раз\\nдва\\nтри', 'partialCredit': true",
            "'type': 'GAP_FILL', 'gapText': 'Язык [[SQL|эскуэль]] запросов', 'forgiveTypos': true",
            "'type': 'OPEN', 'referenceAnswer': 'Эталон'"})
    void questionOfEveryTypeIsKept(String fields) throws Exception {
        Long testId = createTest();

        String body = send("POST", "/api/tests/" + testId + "/questions", questionForm(fields), OWNER)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.testId").value(testId))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonPath.<Map<String, Object>>read("{" + fields.replace('\'', '"') + "}", "$").forEach((field, value) ->
                assertThat(JsonPath.<Object>read(body, "$.question." + field)).as(field).isEqualTo(value));
        // Сохранённую форму можно отправить обратно без изменений.
        String saved = sendBack(JsonPath.<Integer>read(body, "$.id").longValue());
        assertThat(saved).isEqualTo(body);
    }

    @Test
    void badQuestionIsRejectedWithAllReasons() throws Exception {
        send("POST", "/api/tests/" + createTest() + "/questions",
                questionForm("'type': 'SINGLE', 'options': []").replace("Вопрос", " ").replace("5", "101"), OWNER)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("текст вопроса")))
                .andExpect(jsonPath("$.detail", containsString("от 1 до 100")))
                .andExpect(jsonPath("$.detail", containsString("минимум 2 варианта")));
    }

    @Test
    void questionIsChangedAndDeleted() throws Exception {
        Long questionId = addQuestion(createTest());

        send("PUT", "/api/questions/" + questionId, questionForm("'type': 'OPEN', 'referenceAnswer': 'Эталон'"), OWNER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(questionId))
                .andExpect(jsonPath("$.question.type").value("OPEN"));
        send("PUT", "/api/questions/" + questionId, questionForm("'type': 'OPEN'"), OWNER).andExpect(status().isBadRequest());

        send("DELETE", "/api/questions/" + questionId, null, OWNER).andExpect(status().isNoContent());
        send("GET", "/api/questions/" + questionId, null, OWNER).andExpect(status().isNotFound());
    }

    private static final String TRUE_FALSE = questionForm("'type': 'TRUE_FALSE', 'correctAnswer': true");

    /** Недостающие признаки дополняются: в запросе обязательны все. */
    private static String questionForm(String fields) {
        StringBuilder form = new StringBuilder("{'text': 'Вопрос', 'points': 5, ").append(fields);
        for (String flag : List.of("correctAnswer", "partialCredit", "caseSensitive", "forgiveTypos")) {
            if (!fields.contains(flag)) {
                form.append(", '").append(flag).append("': false");
            }
        }
        return form.append("}").toString().replace('\'', '"');
    }

    private static String testForm(String title, String deadline, boolean published) {
        return """
                {"title": "%s", "deadline": %s, "timeLimitMinutes": 20, "mandatory": true, "published": %b}
                """.formatted(title, deadline == null ? "null" : "\"" + deadline + "\"", published);
    }

    private Long createTest() {
        com.project.models.Test test = com.project.models.Test.builder().title("Тест")
                .subject(em.find(Subject.class, subject.getId())).build();
        em.persist(test);
        sectionService.placeItem(test.getSubject(), null, CourseItemType.TEST, test.getId());
        sync();
        return test.getId();
    }

    private Long addQuestion(Long testId) {
        Question question = Question.builder().text("Вопрос").points(5).content(new TrueFalseContent(true))
                .test(em.find(com.project.models.Test.class, testId)).build();
        em.persist(question);
        sync();
        return question.getId();
    }

    private ResultActions save(Long testId, String form) throws Exception {
        return send("PUT", "/api/tests/" + testId + "/settings", form, OWNER);
    }

    private String sendBack(Long questionId) throws Exception {
        String body = send("GET", "/api/questions/" + questionId, null, OWNER)
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String question = body.substring(body.indexOf("\"question\":") + "\"question\":".length(), body.length() - 1);
        return send("PUT", "/api/questions/" + questionId, question, OWNER).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions send(String method, String url, String body, String email) throws Exception {
        Role role = em.createQuery("select role from User where email = :email", Role.class)
                .setParameter("email", email).getSingleResult();
        ResultActions result = mockMvc.perform(request(HttpMethod.valueOf(method), url)
                .contentType(MediaType.APPLICATION_JSON).content(body == null ? "" : body)
                .with(csrf()).with(user(email).authorities(new SimpleGrantedAuthority(role.name()))));
        sync();
        return result;
    }

    private User createUser(String email, Role role) {
        User created = User.builder().email(email).password("-").fullName("Имя").role(role).build();
        em.persist(created);
        return created;
    }

    private void sync() {
        em.flush();
        em.clear();
    }
}
