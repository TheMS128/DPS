package com.project.controllers.api;

import com.project.dto.api.SessionDto;
import com.project.models.User;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Сведения о текущем сеансе: с этого запроса начинается работа интерфейса на React.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/session")
public class SessionApiController {

    private final UserRepository userRepository;

    @GetMapping
    public SessionDto getSession(Authentication auth, @Nullable CsrfToken csrf) {
        User user = userRepository.findByEmail(auth.getName()).orElseThrow();
        return new SessionDto(user.getEmail(), user.getFullName(), user.getRole(),
                user.getGroup() == null ? null : user.getGroup().getGroupName(),
                csrf == null ? null : new SessionDto.CsrfDto(csrf.getHeaderName(), csrf.getParameterName(), csrf.getToken()));
    }
}
