package com.project.services;

import com.project.models.User;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Действия пользователя со своей учётной записью.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserSessionService sessionService;

    /**
     * Меняет пароль и завершает остальные сеансы пользователя: в них мог войти тот, кто узнал старый пароль.
     *
     * @param email     email пользователя, который меняет свой пароль
     * @param current   действующий пароль
     * @param password  новый пароль
     * @param sessionId сеанс, который останется открытым
     * @return false, если действующий пароль указан неверно
     */
    @Transactional
    public boolean changePassword(String email, String current, String password, String sessionId) {
        User user = userRepository.findByEmail(email).orElseThrow();
        if (!passwordEncoder.matches(current, user.getPassword())) {
            log.warn("User [{}] entered a wrong current password", email);
            return false;
        }
        user.setPassword(passwordEncoder.encode(password));
        sessionService.closeOthersAfterCommit(user, sessionId);
        log.info("User [{}] changed the password", email);
        return true;
    }
}
