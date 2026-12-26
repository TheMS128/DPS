package com.project.configs;

import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Учётные записи с известными паролями появляются только в профиле dev.
 */
class DataInitializerTest {

    private static final String[] ADMIN = {"lms.admin.email=boss@test.com", "lms.admin.password=long-secret"};

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UserRepository users;

    @BeforeEach
    void createRepository() {
        users = mock(UserRepository.class);
    }

    @Test
    void devProfileCreatesDefaultAccounts() {
        start("dev");

        assertThat(saved()).extracting(User::getEmail).containsExactly(
                "admin@gmail.com", "teacher@gmail.com", "deanery@gmail.com", "student@gmail.com");
    }

    @ParameterizedTest
    @ValueSource(strings = {"default", "prod"})
    void otherProfilesCreateNobodyWithoutSettings(String profile) {
        start(profile);

        verify(users, never()).save(any());
    }

    @Test
    void firstAdminIsCreatedFromSettings() {
        start("default", ADMIN);

        User admin = saved().getFirst();
        assertThat(saved()).hasSize(1);
        assertThat(admin.getEmail()).isEqualTo("boss@test.com");
        assertThat(admin.getRole()).isEqualTo(Role.ROLE_ADMIN);
        assertThat(encoder.matches("long-secret", admin.getPassword())).isTrue();
    }

    @Test
    void firstAdminNeedsStrongPassword() {
        start("default", "lms.admin.email=boss@test.com", "lms.admin.password=admin");

        verify(users, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"default", "dev"})
    void filledDatabaseIsNotChanged(String profile) {
        when(users.count()).thenReturn(1L);

        start(profile, ADMIN);

        verify(users, never()).save(any());
    }

    private void start(String profile, String... properties) {
        new ApplicationContextRunner()
                .withUserConfiguration(DataInitializer.class)
                .withBean(UserRepository.class, () -> users)
                .withBean(PasswordEncoder.class, () -> encoder)
                .withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues(properties)
                .run(context -> {
                    for (CommandLineRunner runner : context.getBeansOfType(CommandLineRunner.class).values()) {
                        runner.run();
                    }
                });
    }

    private List<User> saved() {
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(users, atLeast(1)).save(captor.capture());
        return captor.getAllValues();
    }
}
