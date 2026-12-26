package com.project.controllers;

import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Пользователь меняет свой пароль.
 * Без {@code @Transactional}: сеансы завершаются только после настоящей фиксации транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PasswordChangeTest {

    private static final String EMAIL = "password-user@test.com";
    private static final String OTHER = "password-other@test.com";
    private static final String OLD = "old-password";
    private static final String NEW = "new-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder encoder;

    /** У каждого теста свой адрес: счётчик попыток живёт в общем контексте. */
    private String address;

    @BeforeEach
    void createOther() {
        address = "password-test-" + System.nanoTime();
        createUser(OTHER, Role.ROLE_STUDENT);
    }

    @AfterEach
    void cleanUp() {
        for (String email : List.of(EMAIL, OTHER)) {
            users.findByEmail(email).ifPresent(users::delete);
        }
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void newPasswordReplacesOldAndClosesOtherSessions(Role role) throws Exception {
        createUser(EMAIL, role);
        MockHttpSession current = openSession(EMAIL, OLD);
        MockHttpSession another = openSession(EMAIL, OLD);
        MockHttpSession stranger = openSession(OTHER, OLD);

        change(current, OLD, NEW, NEW).andExpect(redirectedUrl("/account/password"));

        mockMvc.perform(get("/").session(current)).andExpect(status().isOk());
        mockMvc.perform(get("/").session(another)).andExpect(redirectedUrl("/login?expired"));
        mockMvc.perform(get("/").session(stranger)).andExpect(status().isOk());
        login(EMAIL, OLD).andExpect(redirectedUrl("/login?error"));
        login(EMAIL, NEW).andExpect(redirectedUrl("/"));
        login(OTHER, OLD).andExpect(redirectedUrl("/"));
    }

    @ParameterizedTest
    @CsvSource({
            "wrong-password, new-password, new-password, Текущий пароль указан неверно",
            "'', new-password, new-password, Введите текущий пароль",
            "old-password, new-password, other-password, Новый пароль и его повтор не совпадают",
            "old-password, 1234567, 1234567, не короче 8 символов",
            "old-password, '', '', Введите новый пароль"})
    void mistakeKeepsPasswordAndSessions(String current, String password, String confirmation, String message) throws Exception {
        createUser(EMAIL, Role.ROLE_STUDENT);
        MockHttpSession session = openSession(EMAIL, OLD);
        MockHttpSession another = openSession(EMAIL, OLD);

        change(session, current, password, confirmation).andExpect(status().isOk())
                .andExpect(content().string(containsString(message)));

        assertPasswordIs(OLD);
        mockMvc.perform(get("/").session(another)).andExpect(status().isOk());
    }

    @Test
    void currentPasswordCannotBeGuessed() throws Exception {
        createUser(EMAIL, Role.ROLE_STUDENT);
        MockHttpSession session = openSession(EMAIL, OLD);
        for (int i = 0; i < 10; i++) {
            change(session, "wrong" + i, NEW, NEW).andExpect(content().string(containsString("Текущий пароль указан неверно")));
        }

        change(session, OLD, NEW, NEW).andExpect(content().string(containsString("Слишком много попыток")));

        assertPasswordIs(OLD);
    }

    @Test
    void successResetsAttempts() throws Exception {
        createUser(EMAIL, Role.ROLE_STUDENT);
        MockHttpSession session = openSession(EMAIL, OLD);
        for (int i = 0; i < 9; i++) {
            change(session, "wrong", NEW, NEW);
        }

        change(session, OLD, NEW, NEW).andExpect(redirectedUrl("/account/password"));

        change(session, "wrong", OLD, OLD).andExpect(content().string(containsString("Текущий пароль указан неверно")));
    }

    @Test
    void guestAndForgedRequestAreRejected() throws Exception {
        createUser(EMAIL, Role.ROLE_STUDENT);

        mockMvc.perform(get("/account/password")).andExpect(redirectedUrl("/login"));
        change(new MockHttpSession(), OLD, NEW, NEW).andExpect(redirectedUrl("/login"));
        mockMvc.perform(post("/account/password").session(openSession(EMAIL, OLD))
                        .param("currentPassword", OLD).param("newPassword", NEW).param("confirmation", NEW))
                .andExpect(status().isForbidden());

        assertPasswordIs(OLD);
    }

    private ResultActions change(MockHttpSession session, String current, String password, String confirmation) throws Exception {
        return mockMvc.perform(post("/account/password").session(session).with(csrf()).with(fromAddress())
                .param("currentPassword", current).param("newPassword", password).param("confirmation", confirmation));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/login").with(csrf()).with(fromAddress()).param("username", email).param("password", password));
    }

    private MockHttpSession openSession(String email, String password) throws Exception {
        var result = login(email, password).andExpect(redirectedUrl("/")).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private RequestPostProcessor fromAddress() {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    private void assertPasswordIs(String password) {
        assertThat(encoder.matches(password, users.findByEmail(EMAIL).orElseThrow().getPassword())).isTrue();
    }

    private void createUser(String email, Role role) {
        users.save(User.builder().email(email).password(encoder.encode(OLD)).fullName("Имя").role(role).build());
    }
}
