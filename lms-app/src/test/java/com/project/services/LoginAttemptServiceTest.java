package com.project.services;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Пределы попыток входа: по логину с одного адреса и по адресу целиком.
 */
class LoginAttemptServiceTest {

    private static final String LOGIN = "user@test.com";
    private static final String ADDRESS = "10.0.0.1";

    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final LoginAttemptService service = new LoginAttemptService(() -> now);

    @Test
    void loginIsBlockedUntilWindowEnds() {
        exhaust(LOGIN, ADDRESS);

        assertThat(service.tryStart(LOGIN, ADDRESS)).isFalse();
        assertThat(service.tryStart(" USER@test.com", ADDRESS)).as("другая запись того же логина").isFalse();
        now = now.plus(LoginAttemptService.WINDOW).minusSeconds(1);
        assertThat(service.tryStart(LOGIN, ADDRESS)).isFalse();
        now = now.plus(Duration.ofSeconds(1));
        assertThat(service.tryStart(LOGIN, ADDRESS)).isTrue();
    }

    @Test
    void ownerCanLogInFromAnotherAddress() {
        exhaust(LOGIN, ADDRESS);

        assertThat(service.tryStart(LOGIN, "10.0.0.2")).isTrue();
        assertThat(service.tryStart("other@test.com", ADDRESS)).isTrue();
    }

    @Test
    void successResetsOnlyOwnCounter() {
        exhaust("victim@test.com", ADDRESS);
        for (int i = 0; i < LoginAttemptService.MAX_PER_LOGIN * 3; i++) {
            assertThat(service.tryStart(LOGIN, ADDRESS)).isTrue();
            service.onSuccess(new AuthenticationSuccessEvent(token(LOGIN, ADDRESS)));
        }

        assertThat(service.tryStart("victim@test.com", ADDRESS)).isFalse();
    }

    @Test
    void addressIsBlockedAfterManyFailuresWithDifferentLogins() {
        for (int i = 0; i < LoginAttemptService.MAX_PER_ADDRESS; i++) {
            assertThat(service.tryStart("user" + i, ADDRESS)).isTrue();
            service.onFailure(new AuthenticationFailureBadCredentialsEvent(
                    token("user" + i, ADDRESS), new BadCredentialsException("-")));
        }

        assertThat(service.tryStart(LOGIN, ADDRESS)).isFalse();
        assertThat(service.tryStart(LOGIN, "10.0.0.2")).isTrue();
    }

    @Test
    void addressesOfOneIpv6NetworkAreCountedTogether() {
        exhaust(LOGIN, "2001:db8:0:1::1");

        assertThat(service.tryStart(LOGIN, "2001:db8:0:1:ffff::2")).isFalse();
        assertThat(service.tryStart(LOGIN, "2001:db8:0:2::1")).isTrue();
    }

    private void exhaust(String login, String address) {
        for (int i = 0; i < LoginAttemptService.MAX_PER_LOGIN; i++) {
            assertThat(service.tryStart(login, address)).isTrue();
        }
    }

    private static UsernamePasswordAuthenticationToken token(String login, String address) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(address);
        var token = new UsernamePasswordAuthenticationToken(login, "-");
        token.setDetails(new WebAuthenticationDetails(request));
        return token;
    }
}
