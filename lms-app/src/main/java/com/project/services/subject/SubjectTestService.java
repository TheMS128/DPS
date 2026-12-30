package com.project.services.subject;

import com.project.dto.api.AnswerDto;
import com.project.dto.api.ApiTime;
import com.project.dto.api.AttemptDto;
import com.project.dto.api.AttemptResultDto;
import com.project.dto.api.TestPageDto;
import com.project.models.Question;
import com.project.models.StudentAnswer;
import com.project.models.Subject;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.repositories.QuestionRepository;
import com.project.repositories.StudentAnswerRepository;
import com.project.repositories.TestAttemptRepository;
import com.project.repositories.TestRepository;
import com.project.repositories.UserRepository;
import com.project.services.coursecontent.ContentVisibilityService;
import com.project.services.question.QuestionFormMapper;
import com.project.services.question.QuestionTypes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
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

    /**
     * Запас сверх лимита времени: страница отправляет ответы сама, но запрос может задержаться.
     */
    private static final Duration SUBMIT_GRACE = Duration.ofMinutes(2);

    private final UserRepository userRepository;
    private final TestRepository testRepository;
    private final ContentVisibilityService visibilityService;
    private final QuestionRepository questionRepository;
    private final TestAttemptRepository testAttemptRepository;
    private final QuestionTypes questionTypes;
    private final QuestionFormMapper formMapper;
    private final StudentAnswerRepository studentAnswerRepository;

    /**
     * Собирает страницу теста: условия и попытки пользователя.
     * <p>
     * Если время незавершённой попытки вышло, завершает её по сохранённым ответам.
     *
     * @param testId идентификатор теста.
     * @param email  email текущего пользователя.
     * @return страница теста.
     * @throws SecurityException если тест недоступен для группы студента.
     */
    @Transactional
    public TestPageDto getTestPage(Long testId, String email) {
        log.info("User [{}] requested start info for test ID: {}", email, testId);

        User user = userRepository.findByEmailForUpdate(email).orElseThrow();
        com.project.models.Test test = testRepository.findById(testId).orElseThrow();

        checkAccess(user, test);

        boolean hasActiveAttempt = findActiveAttempt(user, test) != null;
        int attemptsUsed = testAttemptRepository.countByTestIdAndStudentIdAndIsCompletedTrue(testId, user.getId());

        boolean attemptsNotExhausted = test.getMaxAttempts() == null || attemptsUsed < test.getMaxAttempts();
        boolean deadlineNotPassed = test.getDeadline() == null || LocalDateTime.now().isBefore(test.getDeadline());

        boolean canTake = hasActiveAttempt || isStaff(user) || (attemptsNotExhausted && deadlineNotPassed);

        List<AttemptResultDto> results = testAttemptRepository
                .findByTestIdAndStudentIdAndIsCompletedTrueOrderByEndTimeDesc(testId, user.getId()).stream()
                .map(SubjectTestService::toResult)
                .toList();
        Subject subject = test.getSubject();

        log.info("Successfully compiled start info for test ID: {} requested by user [{}]", testId, email);
        return new TestPageDto(test.getId(), subject.getId(), subject.getTitle(), test.getTitle(),
                test.getStatus() == ContentStatus.HIDDEN,
                test.getTimeLimitMinutes(), test.getMaxAttempts(), ApiTime.toInstant(test.getDeadline()),
                attemptsUsed, canTake, hasActiveAttempt, results);
    }

    /**
     * Начинает попытку прохождения теста. Если попытка уже идёт, новая не создаётся.
     *
     * @param testId идентификатор теста.
     * @param email  email текущего пользователя.
     * @throws SecurityException     если тест недоступен.
     * @throws IllegalStateException если попытки исчерпаны или срок сдачи истёк.
     */
    @Transactional
    public void startAttempt(Long testId, String email) {
        User user = userRepository.findByEmailForUpdate(email).orElseThrow();
        com.project.models.Test test = testRepository.findById(testId).orElseThrow();
        checkAccess(user, test);

        if (findActiveAttempt(user, test) != null) {
            return;
        }
        if (!isStaff(user)) {
            int used = testAttemptRepository.countByTestIdAndStudentIdAndIsCompletedTrue(testId, user.getId());
            if (test.getMaxAttempts() != null && used >= test.getMaxAttempts()) {
                log.warn("User [{}] has exhausted all attempts for test ID: {}", email, testId);
                throw new IllegalStateException("Попытки исчерпаны.");
            }
            if (test.getDeadline() != null && LocalDateTime.now().isAfter(test.getDeadline())) {
                log.warn("Deadline passed for test ID: {} by user [{}]", testId, email);
                throw new IllegalStateException("Срок сдачи теста истёк.");
            }
        }

        TestAttempt attempt = testAttemptRepository.save(TestAttempt.builder()
                .test(test)
                .student(user)
                .startTime(LocalDateTime.now())
                .isCompleted(false)
                .score(0f)
                .build());
        createSnapshot(attempt);
        log.info("Created new test attempt ID: {} for user [{}]", attempt.getId(), email);
    }

    /**
     * Собирает вопросы начатой попытки.
     *
     * @param testId идентификатор теста.
     * @param email  email текущего пользователя.
     * @return вопросы и сохранённые ответы.
     * @throws SecurityException     если тест недоступен.
     * @throws IllegalStateException если начатой попытки нет.
     */
    @Transactional
    public AttemptDto getAttempt(Long testId, String email) {
        User user = userRepository.findByEmailForUpdate(email).orElseThrow();
        com.project.models.Test test = testRepository.findById(testId).orElseThrow();
        checkAccess(user, test);

        TestAttempt attempt = findActiveAttempt(user, test);
        if (attempt == null) {
            throw new IllegalStateException("Попытка не начата.");
        }
        if (attempt.getStudentAnswers().isEmpty()) {
            // Попытка начата до появления копий вопросов.
            createSnapshot(attempt);
        }

        LocalDateTime end = endOf(attempt);
        Long secondsLeft = end == null ? null : Math.max(0, Duration.between(LocalDateTime.now(), end).toSeconds());
        return new AttemptDto(attempt.getId(), testId, test.getTitle(), secondsLeft,
                attempt.getStudentAnswers().stream().map(formMapper::toAttemptQuestion).toList());
    }

    /**
     * Сохраняет ответы незавершённой попытки, не проверяя их.
     *
     * @param attemptId идентификатор попытки.
     * @param answers   изменённые ответы; остальные вопросы остаются как были.
     * @param email     email текущего пользователя.
     * @throws IllegalStateException если попытка завершена или её время вышло.
     */
    @Transactional
    public void saveAnswers(Long attemptId, List<AnswerDto> answers, String email) {
        User user = userRepository.findByEmailForUpdate(email).orElseThrow();
        TestAttempt attempt = testAttemptRepository.findByIdAndStudentId(attemptId, user.getId()).orElseThrow();
        if (attempt.getIsCompleted() || isExpired(attempt, user)) {
            log.info("Answers of user [{}] were not saved: attempt ID: {} is over", email, attemptId);
            throw new IllegalStateException("Попытка уже завершена.");
        }
        storeAnswers(attempt, answers);
    }

    /**
     * Проверяет отправленные ответы, рассчитывает баллы и закрывает попытку.
     * <p>
     * Срок сдачи здесь не проверяется: попытка, начатая до него, принимается и после.
     * Если вышло время попытки, присланные ответы не принимаются, оцениваются только сохранённые раньше.
     *
     * @param attemptId идентификатор попытки.
     * @param answers   ответы пользователя.
     * @param email     email текущего пользователя.
     * @return результат завершенной попытки.
     */
    @Transactional
    public AttemptResultDto submit(Long attemptId, List<AnswerDto> answers, String email) {
        log.info("User [{}] submitting test attempt ID: {}", email, attemptId);

        User user = userRepository.findByEmailForUpdate(email).orElseThrow();
        TestAttempt attempt = testAttemptRepository.findByIdAndStudentId(attemptId, user.getId()).orElseThrow();

        if (attempt.getIsCompleted()) {
            log.warn("User [{}] attempted to submit an already completed attempt ID: {}", email, attempt.getId());
            return toResult(attempt);
        }

        if (isExpired(attempt, user)) {
            log.warn("Time limit exceeded for user [{}] on attempt ID: {}. Only saved answers are graded", email, attempt.getId());
        } else {
            storeAnswers(attempt, answers);
        }
        finish(attempt, LocalDateTime.now());

        log.info("Test attempt ID: {} submitted successfully by user [{}]. Final score: {}", attempt.getId(), email, attempt.getScore());
        return toResult(attempt);
    }

    /**
     * Переносит присланные ответы в попытку. Вопросы, которых нет в запросе, не меняются.
     */
    private void storeAnswers(TestAttempt attempt, List<AnswerDto> sent) {
        // Перебираем вопросы попытки, а не присланные ответы: повторы и чужие вопросы не дают баллов.
        Map<Long, AnswerDto> inputs = sent.stream()
                .filter(input -> input.answerId() != null)
                .collect(Collectors.toMap(AnswerDto::answerId, Function.identity(), (first, _) -> first));

        for (StudentAnswer answer : attempt.getStudentAnswers()) {
            AnswerDto input = inputs.get(answer.getId());
            if (input != null) {
                answer.setAnswer(formMapper.toAnswer(answer.getContent(), input));
            }
        }
    }

    /**
     * Проверяет сохранённые ответы и закрывает попытку.
     */
    private void finish(TestAttempt attempt, LocalDateTime endTime) {
        double sum = 0;
        for (StudentAnswer answer : attempt.getStudentAnswers()) {
            answer.setPointsScored(questionTypes.grade(answer.getContent(), answer.getAnswer(), answer.getMaxPoints()));
            sum += answer.getPointsScored();
        }
        attempt.setScore(Math.round(sum * 100) / 100f);
        attempt.setEndTime(endTime);
        attempt.setIsCompleted(true);
    }

    /**
     * Находит незавершённые попытки, время которых вышло.
     */
    @Transactional(readOnly = true)
    public List<ExpiredAttempt> findExpiredAttempts() {
        return testAttemptRepository.findByIsCompletedFalseAndTestTimeLimitMinutesGreaterThan(0).stream()
                .filter(attempt -> isExpired(attempt, attempt.getStudent()))
                .map(attempt -> new ExpiredAttempt(attempt.getId(), attempt.getStudent().getEmail()))
                .toList();
    }

    /**
     * Закрывает просроченную попытку по сохранённым ответам.
     * <p>
     * Попытка читается после блокировки студента: за это время он мог отправить тест сам.
     */
    @Transactional
    public void closeExpiredAttempt(ExpiredAttempt expired) {
        User user = userRepository.findByEmailForUpdate(expired.email()).orElseThrow();
        testAttemptRepository.findByIdAndStudentId(expired.id(), user.getId())
                .filter(attempt -> !attempt.getIsCompleted() && isExpired(attempt, user))
                .ifPresent(this::closeExpired);
    }

    /**
     * Возвращает результат завершённой попытки.
     *
     * @param attemptId идентификатор попытки.
     * @param email     email текущего пользователя.
     * @return результат попытки.
     */
    @Transactional(readOnly = true)
    public AttemptResultDto getResult(Long attemptId, String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return testAttemptRepository.findByIdAndStudentId(attemptId, user.getId())
                .filter(TestAttempt::getIsCompleted)
                .map(SubjectTestService::toResult)
                .orElseThrow();
    }

    private static AttemptResultDto toResult(TestAttempt attempt) {
        com.project.models.Test test = attempt.getTest();
        return new AttemptResultDto(attempt.getId(), test.getId(), test.getTitle(), test.getSubject().getId(),
                ApiTime.toInstant(attempt.getEndTime()), attempt.getScore());
    }

    /**
     * Находит незавершённую попытку. Просроченную завершает по сохранённым ответам: новые уже не примут.
     */
    private TestAttempt findActiveAttempt(User user, com.project.models.Test test) {
        TestAttempt attempt = testAttemptRepository.findFirstByTestIdAndStudentIdAndIsCompletedFalse(test.getId(), user.getId());
        if (attempt == null || !isExpired(attempt, user)) {
            return attempt;
        }
        closeExpired(attempt);
        return null;
    }

    private void closeExpired(TestAttempt attempt) {
        finish(attempt, endOf(attempt));
        log.info("Attempt ID: {} closed: time is over. Score by saved answers: {}", attempt.getId(), attempt.getScore());
    }

    private static boolean isExpired(TestAttempt attempt, User user) {
        LocalDateTime end = endOf(attempt);
        return end != null && !isStaff(user) && LocalDateTime.now().isAfter(end.plus(SUBMIT_GRACE));
    }

    /**
     * Время окончания попытки или null, если лимита времени нет.
     */
    private static LocalDateTime endOf(TestAttempt attempt) {
        Integer limit = attempt.getTest().getTimeLimitMinutes();
        return limit == null || limit <= 0 ? null : attempt.getStartTime().plusMinutes(limit);
    }

    private static boolean isStaff(User user) {
        return user.getRole() == Role.ROLE_ADMIN || user.getRole() == Role.ROLE_TEACHER;
    }

    /**
     * Проверяет, что тест доступен пользователю.
     */
    private void checkAccess(User user, com.project.models.Test test) {
        if (!visibilityService.canViewItem(user, test.getSubject(), CourseItemType.TEST, test.getId(), test.getStatus())) {
            log.warn("Access denied: User [{}] is not permitted to access test ID: {}", user.getEmail(), test.getId());
            throw new SecurityException("Тест недоступен");
        }
    }

    /**
     * Копирует вопросы теста в попытку и фиксирует порядок вариантов.
     */
    private void createSnapshot(TestAttempt attempt) {
        List<StudentAnswer> answers = new ArrayList<>();
        for (Question question : questionRepository.findByTestIdOrderByIdAsc(attempt.getTest().getId())) {
            answers.add(StudentAnswer.builder()
                    .testAttempt(attempt)
                    .question(question)
                    .position(answers.size())
                    .questionText(question.getText())
                    .maxPoints(question.getPoints())
                    .content(questionTypes.arrange(question.getContent()))
                    .build());
        }
        attempt.getStudentAnswers().addAll(studentAnswerRepository.saveAll(answers));
    }

    /**
     * Просроченная попытка и email студента, который её начал.
     */
    public record ExpiredAttempt(Long id, String email) {
    }
}
