package com.project.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

/**
 * Требования к паролю: не короче 8 символов и не длиннее 72 байт, больше BCrypt не принимает.
 * <p>
 * Пустое значение допустимо: в формах правки оно означает «не менять», в формах создания его отсекает {@code @NotBlank}.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = StrongPassword.Validator.class)
public @interface StrongPassword {

    String MESSAGE = "Пароль должен быть не короче 8 символов и не длиннее 72 (кириллицей — 36)";

    String message() default MESSAGE;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /**
     * Проверка пароля, доступная и вне форм.
     */
    class Validator implements ConstraintValidator<StrongPassword, String> {

        private static final int MIN_LENGTH = 8;
        private static final int MAX_BYTES = 72;

        @Override
        public boolean isValid(String password, ConstraintValidatorContext context) {
            return password == null || password.isBlank() || isStrong(password);
        }

        public static boolean isStrong(String password) {
            return password.strip().length() >= MIN_LENGTH
                    && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
        }
    }
}
