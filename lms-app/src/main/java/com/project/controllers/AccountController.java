package com.project.controllers;

import com.project.dto.ChangePasswordDto;
import com.project.services.AccountService;
import com.project.services.LoginAttemptService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Инфраструктурный контроллер для управления процессами доступа.
 * <p>
 * Обеспечивает маршрутизацию для системных страниц: авторизации,
 * смены своего пароля и уведомлений об ограничении прав.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AccountController {

    private static final String PASSWORD_VIEW = "account/password";

    private final AccountService accountService;
    private final LoginAttemptService attemptService;

    /**
     * Отображает страницу входа в систему.
     * <p>
     * Если сессия пользователя уже активна, выполняется перенаправление
     * на главную страницу для исключения повторного ввода учетных данных.
     *
     * @param authentication объект аутентификации из Security Context.
     * @return строка перенаправления "redirect:/" или имя шаблона "login".
     */
    @GetMapping("/login")
    public String login(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {

            log.info("Authenticated user [{}] requested login page. Redirecting to home", authentication.getName());
            return "redirect:/";
        }

        log.info("Anonymous user requested login page");
        return "login";
    }

    /**
     * Показывает форму смены своего пароля.
     *
     * @param changePasswordDto пустая форма.
     * @return имя представления формы.
     */
    @GetMapping("/account/password")
    public String changePassword(ChangePasswordDto changePasswordDto) {
        return PASSWORD_VIEW;
    }

    /**
     * Меняет пароль текущего пользователя.
     * <p>
     * Попытки ввести текущий пароль считаются вместе с попытками входа: иначе его можно было бы подобрать
     * в чужом открытом сеансе.
     *
     * @param dto     заполненная форма.
     * @param result  ошибки проверки формы.
     * @param auth    текущий пользователь.
     * @param request запрос, из которого берутся адрес и сеанс.
     * @param ra      сообщение для следующей страницы.
     * @return редирект на форму при успехе или форма с ошибками.
     */
    @PostMapping("/account/password")
    public String changePassword(@Valid ChangePasswordDto dto,
                                 BindingResult result,
                                 Authentication auth,
                                 HttpServletRequest request,
                                 RedirectAttributes ra) {
        if (!result.hasFieldErrors("newPassword") && !dto.getNewPassword().equals(dto.getConfirmation())) {
            result.rejectValue("confirmation", "mismatch", "Новый пароль и его повтор не совпадают");
        }
        if (result.hasErrors()) {
            return PASSWORD_VIEW;
        }

        String email = auth.getName();
        if (!attemptService.tryStart(email, request.getRemoteAddr())) {
            result.rejectValue("currentPassword", "blocked", "Слишком много попыток. Подождите 15 минут и попробуйте снова");
            return PASSWORD_VIEW;
        }
        if (!accountService.changePassword(email, dto.getCurrentPassword(), dto.getNewPassword(), request.getSession().getId())) {
            result.rejectValue("currentPassword", "wrong", "Текущий пароль указан неверно");
            return PASSWORD_VIEW;
        }

        attemptService.reset(email, request.getRemoteAddr());
        ra.addFlashAttribute("successMessage", "Пароль изменён. На других устройствах нужно войти заново.");
        return "redirect:/account/password";
    }

    /**
     * Отображает страницу ошибки 403 (Доступ запрещен).
     * <p>
     * Метод вызывается при попытке доступа к защищенным ресурсам
     * с недостаточными правами. Отказ сохраняет метод исходного запроса, поэтому подходит любой.
     *
     * @param auth объект аутентификации пользователя.
     * @return имя представления ошибки доступа "access-denied".
     */
    @RequestMapping("/access-denied")
    public String accessDenied(Authentication auth) {
        String username = (auth != null) ? auth.getName() : "anonymous";
        log.warn("Access denied handler triggered for user [{}]", username);

        return "access-denied";
    }
}
