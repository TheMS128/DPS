package com.project.services.admin;

import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.UserRepository;
import com.project.services.UserSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Общий сервис административной панели для работы с пользователями.
 * <p>
 * Предоставляет общие методы поиска, проверки уникальности email, блокировки
 * и удаления любых пользователей, избегая дублирования кода в других сервисах.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final UserSessionService sessionService;

    /**
     * Получает список всех пользователей с указанной ролью.
     *
     * @param role роль для фильтрации.
     * @return отсортированный по ФИО список пользователей.
     */
    @Transactional(readOnly = true)
    public List<User> getUsersByRole(Role role) {
        log.debug("Fetching all users with role: {}", role);
        return userRepository.findByRoleOrderByFullNameAsc(role);
    }

    /**
     * Выполняет поиск пользователей по роли и строке поиска.
     *
     * @param role         роль для фильтрации.
     * @param searchString строка для поиска по ФИО или email.
     * @return список найденных пользователей.
     */
    @Transactional(readOnly = true)
    public List<User> searchUsersByRole(Role role, String searchString) {
        if (searchString == null || searchString.isBlank()) {
            return getUsersByRole(role);
        }
        log.info("Searching for users with role {} by string: '{}'", role, searchString);
        return userRepository.findByRoleAndSearchString(role, searchString.trim().toLowerCase());
    }

    /**
     * Проверяет, занят ли указанный email в системе.
     *
     * @param email проверяемый адрес электронной почты.
     * @return true, если email уже зарегистрирован.
     */
    @Transactional(readOnly = true)
    public boolean isEmailTaken(String email) {
        boolean isTaken = userRepository.existsByEmail(email);
        if (isTaken) {
            log.warn("Validation failed: Email '{}' is already taken", email);
        }
        return isTaken;
    }

    /**
     * Закрывает или снова открывает пользователю вход. При блокировке его сеансы завершаются.
     *
     * @param id      идентификатор пользователя.
     * @param blocked закрыть вход или открыть.
     * @return изменённый пользователь.
     * @throws AccessDeniedException если это администратор: иначе можно было бы остаться без доступа к системе.
     */
    @Transactional
    public User setBlocked(String id, boolean blocked) {
        User user = userRepository.findById(id).orElseThrow();
        if (user.getRole() == Role.ROLE_ADMIN) {
            throw new AccessDeniedException("Администратора заблокировать нельзя");
        }
        user.setBlocked(blocked);
        if (blocked) {
            sessionService.closeAfterCommit(user);
        }
        log.info("User ID: {} {}", id, blocked ? "blocked" : "unblocked");
        return user;
    }

    /**
     * Универсальный метод удаления пользователя по ID. Открытые сеансы пользователя завершаются.
     *
     * @param id идентификатор пользователя.
     * @throws IllegalStateException если пользователь проходил тесты: результаты удалились бы вместе с ним.
     */
    @Transactional
    public void deleteUser(String id) {
        log.info("Initiating deletion of user ID: {}", id);
        userRepository.findById(id).ifPresent(user -> {
            if (!user.getTestAttempts().isEmpty()) {
                throw new IllegalStateException("User has test attempts");
            }
            userRepository.delete(user);
            sessionService.closeAfterCommit(user);
        });
        log.info("User ID: {} successfully deleted", id);
    }
}
