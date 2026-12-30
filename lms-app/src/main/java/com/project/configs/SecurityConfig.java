package com.project.configs;

import com.project.services.AccessTokenService;
import com.project.services.LoginAttemptService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.util.Arrays;

/**
 * Конфигурация безопасности приложения (Spring Security).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * Скрипты выполняются только из своих файлов: внедрённый в страницу код браузер не запустит.
     * Встроенные стили разрешены, на них построена вёрстка; data: нужен картинкам из стилей Bootstrap.
     */
    private static final String CONTENT_SECURITY_POLICY = "default-src 'self'; style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' data:; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'";

    /**
     * На запросы интерфейса отвечаем кодом 401 или 403 без тела: страница входа вместо данных ему не поможет.
     */
    private static final RequestMatcher API = PathPatternRequestMatcher.withDefaults().matcher("/api/**");

    private static final RequestMatcher TOKEN_LOGIN = PathPatternRequestMatcher.withDefaults()
            .matcher(HttpMethod.POST, "/api/auth/token");

    private final Environment environment;

    // Внедряем Environment, чтобы читать текущие активные профили
    public SecurityConfig(Environment environment) {
        this.environment = environment;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    /**
     * Сообщает реестру о закрытых сеансах, иначе он хранил бы их вечно.
     */
    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    /**
     * Проверка почты и пароля для {@link AccessTokenService}. Та же, что у страницы входа.
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) {
        return configuration.getAuthenticationManager();
    }

    /**
     * Мобильное приложение: вход по токену в заголовке, без сеанса и CSRF.
     * <p>
     * Чужой сайт не может добавить к запросу этот заголовок, поэтому защита от CSRF здесь не нужна. Cookie сеанса эта
     * цепочка не читает. Токену доступны только данные и файлы, страниц сайта он не открывает.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain tokenFilterChain(HttpSecurity http, AccessTokenService tokenService) throws Exception {
        DefaultBearerTokenResolver header = new DefaultBearerTokenResolver();
        // Без ProviderManager: он сообщил бы об истёкшем токене как о неудачном входе, и адрес попал бы под LoginAttemptService.
        AuthenticationManager tokens = request -> tokenService.authenticate(((BearerTokenAuthenticationToken) request).getToken())
                .map(user -> UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()))
                .orElseThrow(() -> new InvalidBearerTokenException("Token is not active"));

        http.securityMatcher(request -> TOKEN_LOGIN.matches(request) || hasBearerToken(request))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(TOKEN_LOGIN).permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/subjects/download-lecture", "/subjects/download-lab-attachment",
                                "/labs/submission-file").authenticated()
                        .anyRequest().denyAll()
                )
                .oauth2ResourceServer(server -> server
                        // Старый токен в заголовке не мешает войти заново.
                        .bearerTokenResolver(request -> TOKEN_LOGIN.matches(request) ? null : header.resolve(request))
                        .authenticationManagerResolver(_ -> tokens)
                )
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .logout(logout -> logout.disable())
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY)));
        return http.build();
    }

    private static boolean hasBearerToken(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        return authorization != null && authorization.regionMatches(true, 0, "Bearer", 0, "Bearer".length());
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           SessionRegistry sessionRegistry,
                                           LoginAttemptService loginAttemptService) throws Exception {
        LoginUrlAuthenticationEntryPoint loginPage = new LoginUrlAuthenticationEntryPoint("/login");
        AccessDeniedHandlerImpl deniedPage = new AccessDeniedHandlerImpl();
        deniedPage.setErrorPage("/access-denied");

        boolean isLoadTestProfile = Arrays.asList(environment.getActiveProfiles()).contains("loadtest");

        // Сценарии k6 не передают CSRF-токен, а данные готовят без входа. Профиль работает только со своей базой.
        if (isLoadTestProfile) {
            http.csrf(csrf -> csrf.disable());
            http.authorizeHttpRequests(auth -> auth.requestMatchers("/api/loadtest/**").permitAll());
        }

        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/app/**",
                                "/webjars/**",
                                "/favicon.ico"
                        ).permitAll()

                        .requestMatchers("/login", "/error", "/access-denied").permitAll()

                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/reports/**").hasAnyRole("ADMIN", "DEANERY")
                        .requestMatchers("/course-content/**").hasAnyRole("ADMIN", "TEACHER")

                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("username")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/", true)
                        .permitAll()
                )
                .addFilterBefore(new LoginAttemptFilter(loginAttemptService), UsernamePasswordAuthenticationFilter.class)
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                )
                // Число сеансов не ограничено, реестр нужен, чтобы завершать их из UserSessionService.
                .sessionManagement(session -> session
                        .maximumSessions(-1)
                        .sessionRegistry(sessionRegistry)
                        .expiredSessionStrategy(event -> {
                            if (API.matches(event.getRequest())) {
                                event.getResponse().setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            } else {
                                event.getResponse().sendRedirect(event.getRequest().getContextPath() + "/login?expired");
                            }
                        })
                )
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY)))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, denied) -> {
                            if (API.matches(request)) {
                                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            } else {
                                loginPage.commence(request, response, denied);
                            }
                        })
                        .accessDeniedHandler((request, response, denied) -> {
                            if (API.matches(request)) {
                                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            } else {
                                deniedPage.handle(request, response, denied);
                            }
                        })
                );

        return http.build();
    }
}
