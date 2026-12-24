package com.project.services;

import com.project.models.User;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;

/**
 * Сервис для интеграции пользовательских данных с механизмом Spring Security.
 * <p>
 * Реализует стандартный интерфейс {@link UserDetailsService} для поиска
 * учетных записей пользователей в базе данных по их email.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    /**
     * Выполняет поиск пользователя в базе данных для процесса аутентификации.
     * <p>
     * Метод преобразует доменную сущность {@link User} в объект {@link UserDetails},
     * который используется Spring Security для проверки пароля и прав доступа.
     *
     * @param email адрес электронной почты, используемый в качестве логина.
     * @return объект UserDetails, содержащий данные пользователя и его полномочия.
     * @throws UsernameNotFoundException если пользователь с указанным email не найден.
     */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        log.info("Attempting to load user by email for authentication: [{}]", email);

        User user = userRepository.findByEmail(email)
                .orElseGet(() -> {
                    log.warn("Authentication failed: User with email [{}] not found", email);
                    throw new UsernameNotFoundException("Пользователь с email " + email + " не найден");
                });

        log.info("User [{}] successfully retrieved from database. Role: {}", email, user.getRole().name());

        return new org.springframework.security.core.userdetails.User(
                user.getEmail(),
                user.getPassword(),
                Collections.singletonList(new SimpleGrantedAuthority(user.getRole().name()))
        );
    }
}
