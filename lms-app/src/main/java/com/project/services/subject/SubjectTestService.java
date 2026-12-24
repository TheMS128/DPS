package com.project.services.subject;

import com.project.dto.course.tests.AnswerOptionTakeDto;
import com.project.dto.course.tests.QuestionTakeDto;
import com.project.dto.course.tests.StartTestDto;
import com.project.dto.course.tests.SubmitTestDto;
import com.project.dto.course.tests.TakeTestDto;
import com.project.dto.course.tests.UserAnswerInputDto;
import com.project.models.AnswerOption;
import com.project.models.Question;
import com.project.models.StudentAnswer;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.GroupRepository;
import com.project.repositories.QuestionRepository;
import com.project.repositories.StudentAnswerRepository;
import com.project.repositories.TestAttemptRepository;
import com.project.repositories.TestRepository;
import com.project.repositories.UserRepository;
import com.project.grading.api.OpenAnswerGrader;
import com.project.grading.api.OpenAnswerGradingRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Сервис для управления процессами тестирования.
 * <p>
 * Отвечает за генерацию вариантов тестов, проверку лимитов времени и попыток,
 * а также проверку ответов и расчет итоговых баллов.
 * Включает "режим Бога" (песочницу) для администраторов и преподавателей.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubjectTestService {

    private final UserRepository userRepository;
    private final TestRepository testRepository;
    private final GroupRepository groupRepository;
    private final QuestionRepository questionRepository;
    private final TestAttemptRepository testAttemptRepository;
    private final OpenAnswerGrader openAnswerGrader;
    private final StudentAnswerRepository studentAnswerRepository;

    /**
     * Собирает информацию, необходимую для отображения стартовой страницы теста.
     * <p>
     *
     * @param testId идентификатор теста.
     * @param email  email текущего пользователя.
     * @return DTO с данными для подготовки к тесту.
     * @throws SecurityException если тест недоступен для группы студента.
     */
    @Transactional(readOnly = true)
    public StartTestDto getStartTestInfo(Long testId, String email) {
        log.info("User [{}] requested start info for test ID: {}", email, testId);

        User user = userRepository.findByEmail(email).orElseThrow();
        com.project.models.Test test = testRepository.findById(testId).orElseThrow();

        boolean isStaff = user.getRole() == Role.ROLE_ADMIN || user.getRole() == Role.ROLE_TEACHER;

        if (!isStaff && !groupRepository.existsByStudentsContainingAndSubjectsContaining(user, test.getSubject())) {
            log.warn("Access denied: User [{}] is not permitted to access test ID: {}", email, testId);
            throw new SecurityException("Тест недоступен");
        }

        int attemptsUsed = testAttemptRepository.countByTestIdAndStudentIdAndIsCompletedTrue(testId, user.getId());
        TestAttempt activeAttempt = testAttemptRepository.findFirstByTestIdAndStudentIdAndIsCompletedFalse(testId, user.getId());

        boolean attemptsNotExhausted = test.getMaxAttempts() == null || attemptsUsed < test.getMaxAttempts();
        boolean deadlineNotPassed = test.getDeadline() == null || LocalDateTime.now().isBefore(test.getDeadline());

        boolean canTake = isStaff || (attemptsNotExhausted && deadlineNotPassed);

        List<TestAttempt> pastAttempts = testAttemptRepository
                .findByTestIdAndStudentIdAndIsCompletedTrueOrderByEndTimeDesc(testId, user.getId());

        log.info("Successfully compiled start info for test ID: {} requested by user [{}]", testId, email);
        return new StartTestDto(test, attemptsUsed, canTake, activeAttempt != null, pastAttempts);
    }

    /**
     * Инициализирует процесс прохождения теста, генерируя DTO с вопросами.
     * <p>
     *
     * @param testId идентификатор теста.
     * @param email  email текущего пользователя.
     * @return DTO с данными активного теста.
     * @throws SecurityException если тест недоступен или исчерпаны попытки.
     */
    @Transactional
    public TakeTestDto prepareTakeTest(Long testId, String email) {
        log.info("User [{}] initiating test attempt for test ID: {}", email, testId);

        User user = userRepository.findByEmail(email).orElseThrow();
        com.project.models.Test test = testRepository.findById(testId).orElseThrow();

        boolean isStaff = user.getRole() == Role.ROLE_ADMIN || user.getRole() == Role.ROLE_TEACHER;

        if (!isStaff && !groupRepository.existsByStudentsContainingAndSubjectsContaining(user, test.getSubject())) {
            log.warn("Access denied: User [{}] is not permitted to take test ID: {}", email, testId);
            throw new SecurityException("Тест недоступен");
        }

        TestAttempt attempt = testAttemptRepository.findFirstByTestIdAndStudentIdAndIsCompletedFalse(testId, user.getId());

        if (attempt == null) {
            int used = testAttemptRepository.countByTestIdAndStudentIdAndIsCompletedTrue(testId, user.getId());

            if (!isStaff) {
                if (test.getMaxAttempts() != null && used >= test.getMaxAttempts()) {
                    log.warn("Access denied: User [{}] has exhausted all attempts for test ID: {}", email, testId);
                    throw new SecurityException("Попытки исчерпаны");
                }
                if (test.getDeadline() != null && LocalDateTime.now().isAfter(test.getDeadline())) {
                    log.warn("Access denied: Deadline passed for test ID: {} by user [{}]", testId, email);
                    throw new SecurityException("Срок сдачи теста истек");
                }
            }

            attempt = testAttemptRepository.save(TestAttempt.builder()
                    .test(test)
                    .student(user)
                    .startTime(LocalDateTime.now())
                    .isCompleted(false)
                    .score(0f)
                    .build());
            log.info("Created new test attempt ID: {} for user [{}]", attempt.getId(), email);
        } else {
            log.info("Resumed existing active test attempt ID: {} for user [{}]", attempt.getId(), email);
        }

        TakeTestDto dto = new TakeTestDto();
        dto.setTestId(testId);
        dto.setTestAttemptId(attempt.getId());
        dto.setTitle(attempt.getTest().getTitle());
        dto.setTimeLimitMinutes(attempt.getTest().getTimeLimitMinutes() != null ? attempt.getTest().getTimeLimitMinutes() : 0);
        dto.setStartTime(attempt.getStartTime());

        List<QuestionTakeDto> questionsDto = questionRepository.findByTestIdOrderByIdAsc(test.getId()).stream().map(q -> {
            QuestionTakeDto qDto = new QuestionTakeDto();
            qDto.setQuestionId(q.getId());
            qDto.setText(q.getText());
            qDto.setType(q.getType());
            qDto.setPoints(q.getPoints());

            List<AnswerOptionTakeDto> opts = q.getAnswerOptions().stream().map(o -> {
                AnswerOptionTakeDto oDto = new AnswerOptionTakeDto();
                oDto.setId(o.getId());
                oDto.setText(o.getText());
                return oDto;
            }).collect(Collectors.toList());
            Collections.shuffle(opts);
            qDto.setOptions(opts);
            return qDto;
        }).collect(Collectors.toList());

        dto.setQuestions(questionsDto);

        log.info("Successfully prepared TakeTestDto for test ID: {} requested by user [{}]", testId, email);
        return dto;
    }

    /**
     * Проверяет отправленные ответы, рассчитывает баллы и закрывает попытку.
     * <p>
     *
     * @param dto   объект с ответами пользователя.
     * @param email email текущего пользователя.
     * @return идентификатор завершенной попытки.
     */
    @Transactional
    public Long submitAndCalculateTest(SubmitTestDto dto, String email) {
        log.info("User [{}] submitting test attempt ID: {}", email, dto.getTestAttemptId());

        User user = userRepository.findByEmail(email).orElseThrow();
        TestAttempt attempt = testAttemptRepository.findByIdAndStudentId(dto.getTestAttemptId(), user.getId()).orElseThrow();

        if (attempt.getIsCompleted()) {
            log.warn("User [{}] attempted to submit an already completed attempt ID: {}", email, attempt.getId());
            return attempt.getId();
        }

        attempt.setEndTime(LocalDateTime.now());
        attempt.setIsCompleted(true);

        boolean isStaff = user.getRole() == Role.ROLE_ADMIN || user.getRole() == Role.ROLE_TEACHER;

        if (!isStaff && attempt.getTest().getTimeLimitMinutes() != null && attempt.getTest().getTimeLimitMinutes() > 0) {
            long minutes = ChronoUnit.MINUTES.between(attempt.getStartTime(), attempt.getEndTime());
            if (minutes > (attempt.getTest().getTimeLimitMinutes() + 1)) {
                log.warn("Time limit exceeded for user [{}] on attempt ID: {}. Exceeded by {} minutes. Score set to 0.",
                        email, attempt.getId(), minutes - attempt.getTest().getTimeLimitMinutes());
                attempt.setScore(0f);
                testAttemptRepository.save(attempt);
                return attempt.getId();
            }
        }

        float totalScore = 0f;
        if (dto.getAnswers() != null && !dto.getAnswers().isEmpty()) {
            List<Long> questionIds = dto.getAnswers().stream().map(UserAnswerInputDto::getQuestionId).collect(Collectors.toList());
            Map<Long, Question> questionsMap = questionRepository.findAllById(questionIds).stream()
                    .collect(Collectors.toMap(Question::getId, Function.identity()));

            List<StudentAnswer> answersToSave = new ArrayList<>();

            for (UserAnswerInputDto input : dto.getAnswers()) {
                Question q = questionsMap.get(input.getQuestionId());
                if (q == null) {
                    continue;
                }

                float earnedPoints = 0f;

                if (com.project.models.enums.QuestionType.OPEN.equals(q.getType())) {
                    earnedPoints = openAnswerGrader.grade(
                            new OpenAnswerGradingRequest(input.getTextAnswer(), q.getReferenceAnswer(), q.getPoints()))
                            .awardedPoints();

                    answersToSave.add(StudentAnswer.builder()
                            .testAttempt(attempt)
                            .question(q)
                            .pointsScored(earnedPoints)
                            .textAnswer(input.getTextAnswer())
                            .build());
                } else {
                    List<Long> correctIds = q.getAnswerOptions().stream()
                            .filter(AnswerOption::getIsCorrect)
                            .map(AnswerOption::getId)
                            .collect(Collectors.toList());

                    List<Long> userIds = input.getSelectedOptionIds() != null ? input.getSelectedOptionIds() : new ArrayList<>();

                    boolean isCorrect = correctIds.size() == userIds.size() && correctIds.containsAll(userIds);
                    earnedPoints = isCorrect ? q.getPoints() : 0f;

                    answersToSave.add(StudentAnswer.builder()
                            .testAttempt(attempt)
                            .question(q)
                            .pointsScored(earnedPoints)
                            .selectedOptions(q.getAnswerOptions().stream()
                                    .filter(o -> userIds.contains(o.getId()))
                                    .collect(Collectors.toList()))
                            .build());
                }

                totalScore += earnedPoints;
            }
            studentAnswerRepository.saveAll(answersToSave);
        }

        attempt.setScore(totalScore);
        testAttemptRepository.save(attempt);

        log.info("Test attempt ID: {} submitted successfully by user [{}]. Final score: {}", attempt.getId(), email, totalScore);
        return attempt.getId();
    }

    /**
     * Получает сущность завершенной попытки тестирования для отображения результатов.
     * <p>
     *
     * @param attemptId идентификатор попытки.
     * @param email     email текущего пользователя.
     * @return объект попытки тестирования.
     */
    @Transactional(readOnly = true)
    public TestAttempt getTestResult(Long attemptId, String email) {
        log.info("User [{}] requested test result for attempt ID: {}", email, attemptId);

        User user = userRepository.findByEmail(email).orElseThrow();
        TestAttempt attempt = testAttemptRepository.findByIdAndStudentId(attemptId, user.getId()).orElseThrow();

        log.info("Successfully fetched test result for attempt ID: {} requested by user [{}]", attemptId, email);
        return attempt;
    }
}
