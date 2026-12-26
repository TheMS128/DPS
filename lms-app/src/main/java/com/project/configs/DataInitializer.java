package com.project.configs;

import com.project.dto.validation.StrongPassword;
import com.project.models.User;
import com.project.repositories.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import static com.project.models.enums.Role.*;

/**
 * Класс для инициализации начальных данных в базе данных.
 * <p>
 * В профиле dev создает учетные записи администратора, преподавателя, студента
 * и сотрудника деканата с известными паролями. В остальных случаях создает только
 * администратора, логин и пароль которого заданы в настройках.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Configuration
public class DataInitializer {

    /**
     * Наполняет пустую базу пользователями для разработки. Их пароли общеизвестны.
     *
     * @param userRepository  репозиторий для работы с пользователями.
     * @param passwordEncoder сервис для хеширования паролей.
     * @return объект CommandLineRunner.
     */
    @Bean
    @Profile("dev")
    public CommandLineRunner initData(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return _ -> {
            if (userRepository.count() == 0) {
                log.info("Starting database initialization with default users...");

                User admin = User.builder()
                        .email("admin@gmail.com")
                        .password(passwordEncoder.encode("admin"))
                        .role(ROLE_ADMIN)
                        .fullName("Главный Администратор")
                        .description("Создан автоматически при старте")
                        .build();
                userRepository.save(admin);

                User teacher = User.builder()
                        .email("teacher@gmail.com")
                        .password(passwordEncoder.encode("teacher"))
                        .role(ROLE_TEACHER)
                        .fullName("Иван Преподаватель")
                        .description("Создан автоматически при старте")
                        .build();
                userRepository.save(teacher);

                User deanery = User.builder()
                        .email("deanery@gmail.com")
                        .password(passwordEncoder.encode("deanery"))
                        .role(ROLE_DEANERY)
                        .fullName("Сотрудник Деканата")
                        .description("Создан автоматически при старте")
                        .build();
                userRepository.save(deanery);

                User student = User.builder()
                        .email("student@gmail.com")
                        .password(passwordEncoder.encode("student"))
                        .role(ROLE_STUDENT)
                        .fullName("Петр Студент")
                        .description("Создан автоматически при старте")
                        .build();
                userRepository.save(student);

                log.info("Default users successfully created: admin, teacher, deanery, student");
            }
        };
    }

    /**
     * Создаёт в пустой базе первого администратора с заданными логином и паролем.
     *
     * @param userRepository  репозиторий для работы с пользователями.
     * @param passwordEncoder сервис для хеширования паролей.
     * @param email           логин администратора, переменная LMS_ADMIN_EMAIL.
     * @param password        пароль администратора, переменная LMS_ADMIN_PASSWORD.
     * @return объект CommandLineRunner.
     */
    @Bean
    @Profile("!dev & !test & !loadtest")
    public CommandLineRunner initFirstAdmin(UserRepository userRepository,
                                            PasswordEncoder passwordEncoder,
                                            @Value("${lms.admin.email:}") String email,
                                            @Value("${lms.admin.password:}") String password) {
        return _ -> {
            if (userRepository.count() > 0) {
                return;
            }
            if (email.isBlank() || password.isBlank()) {
                log.warn("В базе нет пользователей, войти нельзя. Задайте LMS_ADMIN_EMAIL и LMS_ADMIN_PASSWORD "
                        + "и перезапустите приложение либо включите профиль dev.");
                return;
            }
            if (!StrongPassword.Validator.isStrong(password)) {
                log.warn("Администратор не создан. LMS_ADMIN_PASSWORD: {}.", StrongPassword.MESSAGE);
                return;
            }
            userRepository.save(User.builder()
                    .email(email.trim())
                    .password(passwordEncoder.encode(password))
                    .role(ROLE_ADMIN)
                    .fullName("Администратор")
                    .description("Создан автоматически при старте")
                    .build());
            log.info("First administrator [{}] created", email.trim());
        };
    }
}
