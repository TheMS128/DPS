package com.project.controllers.api;

import com.jayway.jsonpath.JsonPath;
import com.project.models.AccessToken;
import com.project.models.Group;
import com.project.models.Lecture;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
import com.project.services.AccessTokenService;
import com.project.services.AccountService;
import com.project.services.admin.AdminUserService;
import com.project.storage.FileStorage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Вход мобильного приложения по токену.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AccessTokenTest {

    private static final String STUDENT = "token-student@test.com";
    private static final String TEACHER = "token-teacher@test.com";
    private static final String PASSWORD = "old-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private AdminUserService userService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccessTokenService tokenService;

    @MockitoBean
    private FileStorage fileStorage;

    /** У каждого теста свой адрес: счётчик попыток живёт в общем контексте. */
    private String address;
    private User student;
    private String fileUrl;

    @BeforeEach
    void createCourse() {
        address = "token-test-" + System.nanoTime();
        when(fileStorage.load(anyString())).thenReturn(new ByteArrayResource(new byte[]{1, 2, 3}));
        Group group = Group.builder().groupName("МОБ-1").build();
        em.persist(group);
        student = createUser(STUDENT, Role.ROLE_STUDENT, group);
        User teacher = createUser(TEACHER, Role.ROLE_TEACHER, null);
        Subject subject = Subject.builder().title("Сети").status(ContentStatus.PUBLISHED).build();
        subject.getTeachers().add(teacher);
        em.persist(subject);
        Lecture lecture = Lecture.builder().title("Лекция").subject(subject).status(ContentStatus.PUBLISHED)
                .dateAdded(LocalDateTime.now()).build();
        em.persist(lecture);
        LectureAttachment file = LectureAttachment.builder().filePath("key").originalFileName("a.pdf").lecture(lecture).build();
        em.persist(file);
        fileUrl = "/subjects/download-lecture?id=" + lecture.getId() + "&fileId=" + file.getId();
        em.flush();
    }

    @Test
    void tokenOpensApiWithoutSession() throws Exception {
        String token = login(STUDENT);

        var response = call(get("/api/session"), token).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(STUDENT))
                .andExpect(jsonPath("$.group").value("МОБ-1"))
                .andExpect(jsonPath("$.csrf").value(nullValue()))
                .andReturn();

        assertThat(response.getRequest().getSession(false)).isNull();
        // Метода нет, но запрос до него дошёл: CSRF-токен не потребовался.
        call(post("/api/subjects"), token).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void onlyHashIsStored() throws Exception {
        String token = login(STUDENT);

        assertThat(stored().getTokenHash()).hasSize(64).doesNotContain(token);
        call(get("/api/session"), stored().getTokenHash()).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({"token-student@test.com, wrong", "nobody@test.com, old-password"})
    void wrongCredentialsAreRejected(String email, String password) throws Exception {
        requestToken(email, password, address).andExpect(status().isUnauthorized()).andExpect(content().string(""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"email\": \"a@test.com\", \"password\": \"\"}", "not json"})
    void incompleteRequestIsRejected(String body) throws Exception {
        mockMvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void passwordCannotBeGuessed() throws Exception {
        for (int i = 0; i < 10; i++) {
            requestToken(STUDENT, "wrong" + i, address).andExpect(status().isUnauthorized());
        }

        requestToken(STUDENT, PASSWORD, address).andExpect(status().isTooManyRequests());
        mockMvc.perform(post("/login").with(csrf()).with(from(address)).param("username", STUDENT).param("password", PASSWORD))
                .andExpect(redirectedUrl("/login?blocked"));
        requestToken(STUDENT, PASSWORD, address + "-other").andExpect(status().isOk());
    }

    @Test
    void successResetsAttempts() throws Exception {
        for (int i = 0; i < 9; i++) {
            requestToken(STUDENT, "wrong", address);
        }
        requestToken(STUDENT, PASSWORD, address).andExpect(status().isOk());

        requestToken(STUDENT, "wrong", address).andExpect(status().isUnauthorized());
    }

    @Test
    void addressIsLimitedForAllLogins() throws Exception {
        for (int i = 0; i < 100; i++) {
            requestToken("nobody" + i + "@test.com", "wrong", address).andExpect(status().isUnauthorized());
        }

        requestToken(STUDENT, PASSWORD, address).andExpect(status().isTooManyRequests());
    }

    @Test
    void staleTokensDoNotCloseLogin() throws Exception {
        for (int i = 0; i < 101; i++) {
            call(get("/api/session"), "stale" + i).andExpect(status().isUnauthorized());
        }

        requestToken(STUDENT, PASSWORD, address).andExpect(status().isOk());
    }

    @Test
    void staleTokenDoesNotPreventLogin() throws Exception {
        mockMvc.perform(post("/api/auth/token").header("Authorization", "Bearer stale").with(from(address))
                .contentType(MediaType.APPLICATION_JSON).content(body(STUDENT, PASSWORD))).andExpect(status().isOk());
    }

    @Test
    void requestExtendsToken() throws Exception {
        String token = login(STUDENT);
        assertThat(stored().getExpiresAt()).isCloseTo(Instant.now().plus(Duration.ofMinutes(15)), within(10, ChronoUnit.SECONDS));
        setTimes(Duration.ofMinutes(14), Duration.ofMinutes(1));

        call(get("/api/session"), token).andExpect(status().isOk());

        assertThat(stored().getExpiresAt()).isCloseTo(Instant.now().plus(Duration.ofMinutes(15)), within(10, ChronoUnit.SECONDS));
    }

    @Test
    void idleTokenExpires() throws Exception {
        String token = login(STUDENT);
        setTimes(Duration.ofMinutes(16), Duration.ofSeconds(-1));

        call(get("/api/session"), token).andExpect(status().isUnauthorized());

        tokenService.deleteExpired();
        assertThat(count()).isZero();
    }

    @Test
    void tokenCannotBeExtendedForever() throws Exception {
        String token = login(STUDENT);
        setTimes(Duration.ofHours(12).minusMinutes(5), Duration.ofMinutes(1));

        call(get("/api/session"), token).andExpect(status().isOk());

        assertThat(stored().getExpiresAt()).isCloseTo(Instant.now().plus(Duration.ofMinutes(5)), within(10, ChronoUnit.SECONDS));
    }

    @Test
    void logoutRevokesOnlyOwnToken() throws Exception {
        String phone = login(STUDENT);
        String tablet = login(STUDENT);

        call(request(HttpMethod.DELETE, "/api/auth/token"), phone).andExpect(status().isNoContent());

        call(get("/api/session"), phone).andExpect(status().isUnauthorized());
        call(get("/api/session"), tablet).andExpect(status().isOk());
    }

    @Test
    void blockingRevokesTokensAndClosesLogin() throws Exception {
        String token = login(STUDENT);
        String other = login(TEACHER);

        userService.setBlocked(student.getId(), true);

        call(get("/api/session"), token).andExpect(status().isUnauthorized());
        call(get("/api/session"), other).andExpect(status().isOk());
        requestToken(STUDENT, PASSWORD, address).andExpect(status().isUnauthorized()).andExpect(content().string(""));

        userService.setBlocked(student.getId(), false);
        call(get("/api/session"), token).andExpect(status().isUnauthorized());
        login(STUDENT);
    }

    @Test
    void blockedUserIsRejectedEvenIfTokenRemains() throws Exception {
        String token = login(STUDENT);
        em.createQuery("update User u set u.blocked = true where u.email = :email").setParameter("email", STUDENT).executeUpdate();

        call(get("/api/session"), token).andExpect(status().isUnauthorized());
    }

    @Test
    void newPasswordRevokesTokens() throws Exception {
        String token = login(STUDENT);

        assertThat(accountService.changePassword(STUDENT, PASSWORD, "new-password", "web-session")).isTrue();

        call(get("/api/session"), token).andExpect(status().isUnauthorized());
        requestToken(STUDENT, PASSWORD, address).andExpect(status().isUnauthorized());
        requestToken(STUDENT, "new-password", address).andExpect(status().isOk());
    }

    @Test
    void deletedUserLosesTokens() throws Exception {
        String token = login(STUDENT);

        userService.deleteUser(student.getId());

        call(get("/api/session"), token).andExpect(status().isUnauthorized());
        assertThat(count()).isZero();
    }

    @Test
    void tokenDownloadsFilesByUsualRules() throws Exception {
        call(get(fileUrl), login(TEACHER)).andExpect(status().isOk()).andExpect(content().bytes(new byte[]{1, 2, 3}));
        call(get(fileUrl), login(STUDENT)).andExpect(status().isNotFound());
        call(get("/labs/submission-file?fileId=0"), login(STUDENT)).andExpect(status().isNotFound());
        call(get("/subjects/download-lab-attachment?id=0&fileId=0"), login(STUDENT)).andExpect(status().isNotFound());
        call(get(fileUrl), "stale").andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({"GET, /", "GET, /subjects", "GET, /course-content", "GET, /account/password", "POST, /account/password",
            "POST, /labs/lab/attachment/delete", "GET, /logout", "POST, /logout", "POST, /login"})
    void sitePagesAreClosedForToken(String method, String url) throws Exception {
        call(request(HttpMethod.valueOf(method), url), login(TEACHER)).andExpect(status().isForbidden());
    }

    @Test
    void webSessionIsNotUsedTogetherWithToken() throws Exception {
        var result = mockMvc.perform(post("/login").with(csrf()).with(from(address))
                .param("username", STUDENT).param("password", PASSWORD)).andExpect(redirectedUrl("/")).andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);

        call(post("/api/subjects").session(session), "stale").andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/subjects").session(session)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/session").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.group").value("МОБ-1")).andExpect(jsonPath("$.csrf.token").isNotEmpty());
    }

    private String login(String email) throws Exception {
        String response = requestToken(email, PASSWORD, address).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }

    private ResultActions requestToken(String email, String password, String from) throws Exception {
        sync();
        return mockMvc.perform(post("/api/auth/token").with(from(from))
                .contentType(MediaType.APPLICATION_JSON).content(body(email, password)));
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token) throws Exception {
        sync();
        return mockMvc.perform(request.with(from(address)).header("Authorization", "Bearer " + token));
    }

    private static String body(String email, String password) {
        return "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}";
    }

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    /**
     * Делает вид, что вход был раньше.
     */
    private void setTimes(Duration age, Duration left) {
        em.createQuery("update AccessToken t set t.createdAt = :created, t.expiresAt = :expires")
                .setParameter("created", Instant.now().minus(age)).setParameter("expires", Instant.now().plus(left)).executeUpdate();
    }

    private AccessToken stored() {
        sync();
        return em.createQuery("from AccessToken", AccessToken.class).getSingleResult();
    }

    private long count() {
        return em.createQuery("select count(t) from AccessToken t", Long.class).getSingleResult();
    }

    private User createUser(String email, Role role, Group group) {
        User user = User.builder().email(email).password(encoder.encode(PASSWORD)).fullName("Имя").role(role).group(group).build();
        em.persist(user);
        return user;
    }

    private void sync() {
        em.flush();
        em.clear();
    }
}
