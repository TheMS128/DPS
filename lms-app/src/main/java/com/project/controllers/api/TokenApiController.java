package com.project.controllers.api;

import com.project.dto.api.TokenDto;
import com.project.dto.api.TokenRequestDto;
import com.project.services.AccessTokenService;
import com.project.services.LoginAttemptService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Вход и выход мобильного приложения. Веб-интерфейс входит через {@code /login}.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/token")
public class TokenApiController {

    private final AccessTokenService tokenService;
    private final LoginAttemptService attemptService;

    @PostMapping
    public TokenDto login(@Valid @RequestBody TokenRequestDto dto, HttpServletRequest request) {
        if (!attemptService.tryStart(dto.email(), request.getRemoteAddr())) {
            throw new TooManyAttemptsException();
        }
        return tokenService.issue(dto.email(), dto.password(), new WebAuthenticationDetails(request.getRemoteAddr(), null));
    }

    /**
     * Отзывает токен, с которым пришёл запрос. Остальные входы пользователя не меняются.
     */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        String token = new DefaultBearerTokenResolver().resolve(request);
        if (token != null) {
            tokenService.revoke(token);
        }
    }

    /**
     * Причина не уточняется: по ответу нельзя узнать, есть ли такой пользователь и закрыт ли ему вход.
     */
    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public void handleRejectedLogin() {
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public void handleTooManyAttempts() {
    }

    private static final class TooManyAttemptsException extends RuntimeException {
    }
}
