package com.project.controllers;

import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Вход с ограничением попыток и требования к паролю в формах администратора.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LoginProtectionTest {

    private static final String EMAIL = "login-user@test.com";
    private static final String PASSWORD = "right-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder encoder;

    private User student;

    @BeforeEach
    void createStudent() {
        student = users.saveAndFlush(User.builder().email(EMAIL).password(encoder.encode(PASSWORD))
                .fullName("Студент").role(Role.ROLE_STUDENT).build());
    }

    @Test
    void guessingIsStoppedEvenWithRightPassword() throws Exception {
        for (int i = 0; i < 10; i++) {
            login("wrong" + i, "192.0.2.1").andExpect(redirectedUrl("/login?error"));
        }

        login(PASSWORD, "192.0.2.1").andExpect(redirectedUrl("/login?blocked"));
        login(PASSWORD, "192.0.2.2").andExpect(redirectedUrl("/"));
        mockMvc.perform(get("/login?blocked")).andExpect(content().string(containsString("Слишком много попыток входа")));
    }

    @Test
    void successfulLoginResetsAttempts() throws Exception {
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 9; i++) {
                login("wrong", "192.0.2.3").andExpect(redirectedUrl("/login?error"));
            }
            login(PASSWORD, "192.0.2.3").andExpect(redirectedUrl("/"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"student", "teacher", "deanery"})
    void weakPasswordIsRejectedOnCreation(String kind) throws Exception {
        String dto = "create" + kind.substring(0, 1).toUpperCase() + kind.substring(1) + "Dto";
        for (String weak : new String[]{"1234567", "x" + " ".repeat(10), "x".repeat(73), "п".repeat(37)}) {
            submit("/admin/" + kind + "/create", "new-user@test.com", weak).andExpect(status().isOk())
                    .andExpect(model().attributeHasFieldErrors(dto, "password"))
                    .andExpect(content().string(containsString("не короче 8 символов")));
        }
        assertThat(users.existsByEmail("new-user@test.com")).isFalse();

        submit("/admin/" + kind + "/create", "new-user@test.com", "п".repeat(36)).andExpect(status().is3xxRedirection());
        assertThat(users.existsByEmail("new-user@test.com")).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"student,1234567,false", "teacher,1234567,false", "deanery,1234567,false",
            "student,12345678,true", "teacher,12345678,true", "deanery,12345678,true",
            "student,'',true", "teacher,'',true", "deanery,'',true"})
    void passwordIsCheckedOnEdit(String kind, String password, boolean accepted) throws Exception {
        submit("/admin/" + kind + "/edit", EMAIL, password)
                .andExpect(accepted ? status().is3xxRedirection() : status().isOk());

        String expected = accepted && !password.isEmpty() ? password : PASSWORD;
        assertThat(encoder.matches(expected, users.findByEmail(EMAIL).orElseThrow().getPassword())).isTrue();
    }

    private ResultActions login(String password, String address) throws Exception {
        return mockMvc.perform(post("/login").param("username", EMAIL).param("password", password).with(csrf())
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                }));
    }

    private ResultActions submit(String path, String email, String password) throws Exception {
        return mockMvc.perform(post(path).with(csrf())
                .with(user("admin").authorities(new SimpleGrantedAuthority(Role.ROLE_ADMIN.name())))
                .param("id", student.getId()).param("fullName", "Новое Имя").param("email", email).param("password", password));
    }
}
