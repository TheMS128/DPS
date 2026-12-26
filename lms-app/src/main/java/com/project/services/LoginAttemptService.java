package com.project.services;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ограничивает подбор пароля.
 * <p>
 * Попытки считаются для пары «логин и адрес», а не для логина целиком: иначе любой мог бы закрыть вход
 * другому человеку, вводя за него неверный пароль. Второй предел, на адрес, мешает перебирать логины;
 * он выше, потому что за одним адресом может сидеть вся аудитория. Счётчики живут в памяти приложения.
 */
@Slf4j
@Service
public class LoginAttemptService {

    static final int MAX_PER_LOGIN = 10;
    static final int MAX_PER_ADDRESS = 100;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private static final int MAX_LOGIN_LENGTH = 255;
    private static final int CLEANUP_SIZE = 10_000;
    private static final int IPV6_BYTES = 16;
    private static final int IPV6_NETWORK_BYTES = 8;

    private final InstantSource clock;
    private final Map<Key, Attempts> byLogin = new ConcurrentHashMap<>();
    private final Map<String, Attempts> byAddress = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService() {
        this(InstantSource.system());
    }

    LoginAttemptService(InstantSource clock) {
        this.clock = clock;
    }

    /**
     * Учитывает попытку входа до проверки пароля, поэтому одновременные запросы предел не обходят.
     *
     * @return false, если предел исчерпан и пароль проверять нельзя
     */
    public boolean tryStart(String login, String remoteAddress) {
        String address = network(remoteAddress);
        removeExpired(byLogin);
        removeExpired(byAddress);
        Attempts failures = byAddress.get(address);
        if (failures != null && !isExpired(failures) && failures.count() >= MAX_PER_ADDRESS) {
            log.warn("Login blocked for address [{}]: too many failures", address);
            return false;
        }
        if (increment(byLogin, Key.of(login, address)) > MAX_PER_LOGIN) {
            log.warn("Login blocked for one account from address [{}]: too many attempts", address);
            return false;
        }
        return true;
    }

    /**
     * Обнуляет счётчик после верного пароля, введённого вне страницы входа.
     */
    public void reset(String login, String remoteAddress) {
        byLogin.remove(Key.of(login, network(remoteAddress)));
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        String address = addressOf(event.getAuthentication());
        if (address != null) {
            byLogin.remove(Key.of(event.getAuthentication().getName(), address));
        }
    }

    @EventListener
    public void onFailure(AbstractAuthenticationFailureEvent event) {
        String address = addressOf(event.getAuthentication());
        if (address != null) {
            increment(byAddress, address);
        }
    }

    private <K> int increment(Map<K, Attempts> attempts, K key) {
        return attempts.merge(key, new Attempts(clock.instant(), 1), (old, first) ->
                isExpired(old) ? first : new Attempts(old.start(), old.count() + 1)).count();
    }

    private boolean isExpired(Attempts attempts) {
        return !clock.instant().isBefore(attempts.start().plus(WINDOW));
    }

    private void removeExpired(Map<?, Attempts> attempts) {
        if (attempts.size() > CLEANUP_SIZE) {
            attempts.values().removeIf(this::isExpired);
        }
    }

    private static String addressOf(Authentication authentication) {
        return authentication.getDetails() instanceof WebAuthenticationDetails details
                ? network(details.getRemoteAddress()) : null;
    }

    /**
     * Адреса IPv6 сводятся к сети /64: в ней у одного клиента сколько угодно адресов.
     */
    private static String network(String address) {
        if (address == null || !address.contains(":")) {
            return address;
        }
        try {
            byte[] bytes = InetAddress.ofLiteral(address).getAddress();
            return bytes.length == IPV6_BYTES ? HexFormat.of().formatHex(bytes, 0, IPV6_NETWORK_BYTES) : address;
        } catch (IllegalArgumentException e) {
            return address;
        }
    }

    private record Key(String login, String address) {

        static Key of(String login, String address) {
            String normalized = login == null ? "" : login.strip().toLowerCase(Locale.ROOT);
            return new Key(normalized.substring(0, Math.min(normalized.length(), MAX_LOGIN_LENGTH)), address);
        }
    }

    private record Attempts(Instant start, int count) {
    }
}
