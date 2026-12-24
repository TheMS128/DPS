package com.project.controllers.loadtest;

import com.project.models.AnswerOption;
import com.project.models.Group;
import com.project.models.Question;
import com.project.models.Subject;
import com.project.models.Test;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.QuestionType;
import com.project.models.enums.Role;
import com.project.repositories.GroupRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.TestRepository;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@RestController
@RequestMapping("/api/loadtest")
@Profile("loadtest")
@RequiredArgsConstructor
public class LoadTestSeederController {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final SubjectRepository subjectRepository;
    private final TestRepository testRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    @PostMapping("/setup")
    public ResponseEntity<Map<String, Long>> setupData() {
        log.info("--- LOAD TEST SETUP INITIATED ---");

        cleanDatabaseManual();

        Group group = Group.builder()
                .groupName("LOAD_TEST_GROUP")
                .build();
        group = groupRepository.save(group);

        Subject subject = Subject.builder()
                .title("LOAD_TEST_SUBJECT")
                .status(ContentStatus.PUBLISHED)
                .enrolledGroups(Set.of(group))
                .build();
        subject = subjectRepository.save(subject);

        Test test = Test.builder()
                .title("STRESS TEST EXAM")
                .subject(subject)
                .status(ContentStatus.PUBLISHED)
                .isMandatory(true)
                .maxAttempts(5)
                .build();

        Question question = Question.builder()
                .test(test)
                .text("Сколько будет 2 + 2?")
                .type(QuestionType.SINGLE)
                .points(10)
                .build();

        AnswerOption correctOption = AnswerOption.builder()
                .question(question)
                .text("4")
                .isCorrect(true)
                .build();

        AnswerOption wrongOption = AnswerOption.builder()
                .question(question)
                .text("5")
                .isCorrect(false)
                .build();

        question.setAnswerOptions(List.of(correctOption, wrongOption));
        test.setQuestions(List.of(question));
        test = testRepository.save(test);

        List<User> usersToSave = new ArrayList<>();

        String encodedPassword = passwordEncoder.encode("12345");

        usersToSave.add(User.builder()
                .email("loadtest_admin@test.com")
                .password(encodedPassword)
                .fullName("Load Admin")
                .role(Role.ROLE_ADMIN)
                .build());

        for (int i = 1; i <= 10; i++) {
            usersToSave.add(User.builder()
                    .email("loadtest_deanery_" + i + "@test.com")
                    .password(encodedPassword)
                    .fullName("Load Deanery " + i)
                    .role(Role.ROLE_DEANERY)
                    .build());
        }

        for (int i = 1; i <= 100; i++) {
            usersToSave.add(User.builder()
                    .email("loadtest_teacher_" + i + "@test.com")
                    .password(encodedPassword)
                    .fullName("Load Teacher " + i)
                    .role(Role.ROLE_TEACHER)
                    .build());
        }

        for (int i = 1; i <= 1000; i++) {
            usersToSave.add(User.builder()
                    .email("loadtest_student_" + i + "@test.com")
                    .password(encodedPassword)
                    .fullName("Load Student " + i)
                    .role(Role.ROLE_STUDENT)
                    .group(group) // Привязываем к тестовой группе
                    .build());
        }

        // 5. Пакетное сохранение (Batch Insert)
        log.info("Saving {} users to database... This might take a few seconds.", usersToSave.size());
        userRepository.saveAll(usersToSave);

        log.info("--- LOAD TEST SETUP COMPLETED ---");
        return ResponseEntity.ok(Map.of("testId", test.getId()));
    }

    @PostMapping("/teardown")
    public ResponseEntity<Void> teardownData() {
        log.info("--- LOAD TEST TEARDOWN INITIATED ---");
        cleanDatabaseManual();
        log.info("--- LOAD TEST TEARDOWN COMPLETED ---");
        return ResponseEntity.ok().build();
    }

    private void cleanDatabaseManual() {
        log.info("Executing FAST TRUNCATE cleanup for loadtest database...");
        try {
            String sql = "TRUNCATE TABLE users, groups, subjects, tests, questions, answer_options CASCADE;";
            jdbcTemplate.execute(sql);
            log.info("Database truncated successfully.");
        } catch (Exception e) {
            log.error("Failed to truncate database: {}", e.getMessage());
        }
    }
}
