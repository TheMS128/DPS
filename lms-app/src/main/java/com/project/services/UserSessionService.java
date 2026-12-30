package com.project.services;

import com.project.models.User;
import com.project.repositories.AccessTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Завершает открытые сеансы пользователя и отзывает токены мобильного приложения, когда прежний вход больше не должен действовать.
 * <p>
 * Сеанс хранит email и роль на момент входа, поэтому без этого удалённый пользователь продолжал бы работать.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserSessionService {

    private final SessionRegistry sessionRegistry;
    private final AccessTokenRepository tokenRepository;

    /**
     * Завершает сеансы пользователя после успешной фиксации текущей транзакции.
     * Если изменение откатится, сеансы останутся.
     *
     * @param user пользователь с тем email, под которым он входил
     */
    public void closeAfterCommit(User user) {
        closeOthersAfterCommit(user, null);
    }

    /**
     * То же, но один сеанс остаётся открытым: тот, в котором пользователь сам меняет свои данные.
     *
     * @param user          пользователь с тем email, под которым он входил
     * @param keptSessionId идентификатор сеанса, который нужно оставить, или {@code null}
     */
    public void closeOthersAfterCommit(User user, String keptSessionId) {
        // Токены хранятся в базе, поэтому отзываются в той же транзакции.
        tokenRepository.deleteByUser(user.getId());
        String email = user.getEmail();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

            @Override
            public void afterCommit() {
                close(email, keptSessionId);
            }
        });
    }

    private void close(String email, String keptSessionId) {
        sessionRegistry.getAllPrincipals().stream()
                .filter(principal -> principal instanceof UserDetails details && details.getUsername().equals(email))
                .flatMap(principal -> sessionRegistry.getAllSessions(principal, false).stream())
                .filter(session -> !session.getSessionId().equals(keptSessionId))
                .forEach(SessionInformation::expireNow);
        log.info("Sessions of user [{}] closed", email);
    }
}
