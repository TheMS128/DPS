package com.project.services;

import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Вход по старому паролю в тот момент, когда пароль меняют. Без {@code @Transactional}: нужны две настоящие транзакции.
 */
@SpringBootTest
@ActiveProfiles("test")
class ParallelPasswordChangeTest {

    private static final String EMAIL = "parallel-token@test.com";

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccessTokenService tokenService;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private TransactionTemplate transaction;

    @BeforeEach
    void createUser() {
        users.save(User.builder().email(EMAIL).password(encoder.encode("old-password")).fullName("Имя").role(Role.ROLE_STUDENT).build());
    }

    @AfterEach
    void cleanUp() {
        users.findByEmail(EMAIL).ifPresent(users::delete);
    }

    @Test
    void oldPasswordDoesNotGiveTokenThatOutlivesChange() {
        CompletableFuture<?> login = transaction.execute(_ -> {
            accountService.changePassword(EMAIL, "old-password", "new-password", null);
            CompletableFuture<?> started = CompletableFuture.supplyAsync(() ->
                    tokenService.issue(EMAIL, "old-password", new WebAuthenticationDetails("parallel", null)));
            // Пока смена пароля не зафиксирована, вход ждёт.
            assertThatThrownBy(() -> started.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
            return started;
        });

        assertThatThrownBy(() -> login.get(10, TimeUnit.SECONDS)).hasCauseInstanceOf(BadCredentialsException.class);
    }
}
