package com.project.configs;

import com.project.models.User;
import com.project.repositories.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import static com.project.models.enums.Role.*;

/**
 * Класс для инициализации начальных данных в базе данных.
 * <p>
 * Создает учетные записи администратора, преподавателя, студента
 * и сотрудника деканата при первом запуске приложения.
 * Активен только если не запущен профиль 'test'.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Configuration
public class DataInitializer {

    /**
     * Выполняет наполнение базы данных базовыми пользователями.
     *
     * @param userRepository  репозиторий для работы с пользователями.
     * @param passwordEncoder сервис для хеширования паролей.
     * @return объект CommandLineRunner.
     */
    @Bean
    @Profile("!test")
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
}
