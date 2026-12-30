package com.project.services;

import com.project.dto.api.TokenDto;
import com.project.models.AccessToken;
import com.project.models.User;
import com.project.repositories.AccessTokenRepository;
import com.project.repositories.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Вход мобильного приложения по токену.
 * <p>
 * Токен — случайная строка без данных внутри, поэтому отозвать его можно сразу, удалив запись. Он длинный и
 * случайный, подобрать его по хешу нельзя, так что медленный хеш, как у паролей, не нужен.
 */
@Slf4j
@Service
public class AccessTokenService {

    private static final int TOKEN_BYTES = 32;

    /** Срок сдвигается не чаще: иначе каждое чтение было бы ещё и записью в базу. */
    private static final Duration EXTENSION_STEP = Duration.ofMinutes(1);

    private final SecureRandom random = new SecureRandom();
    private final AccessTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final Duration idleTimeout;
    private final Duration maxLifetime;

    public AccessTokenService(AccessTokenRepository tokenRepository,
                              UserRepository userRepository,
                              AuthenticationManager authenticationManager,
                              @Value("${lms.access-token.idle-timeout}") Duration idleTimeout,
                              @Value("${lms.access-token.max-lifetime}") Duration maxLifetime) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.authenticationManager = authenticationManager;
        this.idleTimeout = idleTimeout;
        this.maxLifetime = maxLifetime;
    }

    /**
     * Проверяет пароль так же, как страница входа, и выдаёт новый токен. Прежние токены продолжают действовать.
     *
     * @param details адрес клиента: по нему {@link LoginAttemptService} считает неудачные попытки
     * @throws AuthenticationException если пароль неверен или вход закрыт
     */
    @Transactional
    public TokenDto issue(String email, String password, WebAuthenticationDetails details) {
        // Строка пользователя занята до конца транзакции, см. AccessTokenRepository.deleteByUser.
        Optional<User> user = userRepository.findByEmailForUpdate(email);
        var credentials = UsernamePasswordAuthenticationToken.unauthenticated(email, password);
        credentials.setDetails(details);
        authenticationManager.authenticate(credentials);

        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = Instant.now();
        AccessToken saved = tokenRepository.save(AccessToken.builder().tokenHash(hash(token)).user(user.orElseThrow())
                .createdAt(now).expiresAt(expiration(now, now)).build());
        log.info("Access token issued for user [{}]", email);
        return new TokenDto(token, saved.getExpiresAt());
    }

    /**
     * Находит владельца токена и продлевает срок. Роль и блокировка берутся из базы при каждом запросе.
     *
     * @return пусто, если токен неизвестен, отозван или истёк либо вход пользователю закрыт
     */
    @Transactional
    public Optional<UserDetails> authenticate(String token) {
        Instant now = Instant.now();
        return tokenRepository.findActive(hash(token), now)
                .filter(found -> !found.getUser().isBlocked())
                .map(found -> {
                    Instant expiresAt = expiration(found.getCreatedAt(), now);
                    if (Duration.between(found.getExpiresAt(), expiresAt).compareTo(EXTENSION_STEP) >= 0) {
                        tokenRepository.extend(found.getTokenHash(), expiresAt);
                    }
                    return CustomUserDetailsService.toUserDetails(found.getUser());
                });
    }

    @Transactional
    public void revoke(String token) {
        tokenRepository.deleteByHash(hash(token));
    }

    /**
     * Убирает истёкшие записи. На вход не влияет: истёкший токен и так не действует.
     */
    @Scheduled(initialDelay = 1, fixedDelay = 60, timeUnit = TimeUnit.MINUTES)
    @Transactional
    public void deleteExpired() {
        int deleted = tokenRepository.deleteExpired(Instant.now());
        log.debug("Expired access tokens deleted: {}", deleted);
    }

    private Instant expiration(Instant createdAt, Instant now) {
        Instant idle = now.plus(idleTimeout);
        Instant last = createdAt.plus(maxLifetime);
        return idle.isBefore(last) ? idle : last;
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
