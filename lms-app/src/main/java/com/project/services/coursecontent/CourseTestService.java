package com.project.services.coursecontent;

import com.project.dto.course.tests.StudentResultDto;
import com.project.dto.course.tests.TestDto;
import com.project.dto.course.tests.TestStatsDto;
import com.project.models.Question;
import com.project.models.Test;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.repositories.QuestionRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.TestAttemptRepository;
import com.project.repositories.TestRepository;
import com.project.repositories.projections.TestQuestionCountView;
import com.project.services.question.QuestionTypes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

/**
 * Сервис управления тестами учебного курса.
 * <p>
 * Инкапсулирует логику создания, валидации параметров тестов,
 * проверки возможности публикации и агрегации статистики по результатам.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseTestService {

    private final TestRepository testRepository;
    private final QuestionRepository questionRepository;
    private final SubjectRepository subjectRepository;
    private final TestAttemptRepository testAttemptRepository;
    private final CourseDashboardService courseDashboardService;
    private final CourseSectionService sectionService;
    private final QuestionTypes questionTypes;

    /**
     * Проверяет права доступа к тесту через связанный предмет.
     * <p>
     *
     * @param testId  идентификатор теста.
     * @param email   email текущего пользователя.
     * @param isAdmin флаг администратора.
     * @return true, если доступ разрешен, иначе false.
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional(readOnly = true)
    public boolean hasAccessByTest(Long testId, String email, boolean isAdmin) {
        log.debug("Verifying access rights for test ID: {}", testId);
        Test test = testRepository.findById(testId).orElseThrow();
        return courseDashboardService.hasAccessBySubject(test.getSubject().getId(), email, isAdmin);
    }

    /**
     * Находит тест по его идентификатору.
     * <p>
     *
     * @param testId идентификатор.
     * @return сущность Test.
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional(readOnly = true)
    public Test getTestById(Long testId) {
        log.debug("Fetching test entity for ID: {}", testId);
        return testRepository.findById(testId).orElseThrow();
    }

    /**
     * Получает сводную информацию о количестве вопросов в тестах предмета.
     * <p>
     * Вызывает проекцию репозитория для высокопроизводительного подсчета вопросов.
     *
     * @param subjectId идентификатор предмета.
     * @return ассоциативный массив (Map), где ключ — ID теста, значение — количество вопросов.
     */
    @Transactional(readOnly = true)
    public Map<Long, Long> getTestQuestionCounts(Long subjectId) {
        log.debug("Calculating question metrics for subject ID: {}", subjectId);
        Map<Long, Long> questionCounts = new LinkedHashMap<>();
        for (TestQuestionCountView view : questionRepository.countBySubjectId(subjectId)) {
            questionCounts.put(view.getTestId(), view.getQuestionCount());
        }
        return questionCounts;
    }

    /**
     * Создает новый тест в скрытом статусе.
     * <p>
     *
     * @param dto данные параметров нового теста из формы.
     * @throws NoSuchElementException если предмет не найден.
     */
    @Transactional
    public Long createTest(TestDto dto) {
        log.debug("Initializing test creation for subject ID: {}", dto.getSubjectId());
        Test test = Test.builder()
                .title(dto.getTitle())
                .subject(subjectRepository.findById(dto.getSubjectId()).orElseThrow())
                .deadline(dto.getDeadline())
                .timeLimitMinutes(dto.getTimeLimitMinutes())
                .maxAttempts(dto.getMaxAttempts())
                .isMandatory(dto.getIsMandatory() != null ? dto.getIsMandatory() : true)
                .status(ContentStatus.HIDDEN)
                .build();

        testRepository.save(test);
        sectionService.placeItem(test.getSubject(), dto.getSectionId(), CourseItemType.TEST, test.getId());
        log.info("New test '{}' created and hidden for subject ID: {}. Mandatory status: {}",
                dto.getTitle(), dto.getSubjectId(), test.getIsMandatory());
        return test.getId();
    }

    /**
     * Подготавливает DTO теста для формы редактирования.
     * <p>
     *
     * @param testId идентификатор теста.
     * @return объект TestDto.
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional(readOnly = true)
    public TestDto getTestEditDto(Long testId) {
        log.debug("Mapping test entity to DTO for editing. Test ID: {}", testId);
        Test test = testRepository.findById(testId).orElseThrow();

        TestDto dto = new TestDto();
        dto.setId(test.getId());
        dto.setSubjectId(test.getSubject().getId());
        dto.setTitle(test.getTitle());
        dto.setDeadline(test.getDeadline());
        dto.setTimeLimitMinutes(test.getTimeLimitMinutes());
        dto.setMaxAttempts(test.getMaxAttempts());
        dto.setStatus(test.getStatus());
        dto.setIsMandatory(test.getIsMandatory());

        return dto;
    }

    /**
     * Обновляет настройки существующего теста.
     * <p>
     *
     * @param dto обновленные данные теста.
     * @return идентификатор предмета для редиректа.
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional
    public Long updateTest(TestDto dto) {
        log.debug("Updating metadata for test ID: {}", dto.getId());
        Test test = testRepository.findById(dto.getId()).orElseThrow();

        test.setTitle(dto.getTitle());
        test.setDeadline(dto.getDeadline());
        test.setTimeLimitMinutes(dto.getTimeLimitMinutes());
        test.setMaxAttempts(dto.getMaxAttempts());
        test.setStatus(dto.getStatus());
        test.setIsMandatory(dto.getIsMandatory() != null ? dto.getIsMandatory() : true);

        testRepository.save(test);
        log.info("Test ID: {} configuration updated successfully. Mandatory status: {}", dto.getId(), test.getIsMandatory());
        return test.getSubject().getId();
    }

    /**
     * Удаляет тест и весь зависимый от него контент.
     * <p>
     * Вызывает каскадное удаление вопросов и вариантов ответов.
     *
     * @param testId идентификатор удаляемого теста.
     * @return идентификатор предмета для редиректа.
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional
    public Long deleteTest(Long testId) {
        log.info("Initiating deletion of test ID: {}", testId);
        Test test = testRepository.findById(testId).orElseThrow();
        Long subjectId = test.getSubject().getId();

        testRepository.delete(test);
        sectionService.removeItem(CourseItemType.TEST, testId);
        log.info("Test ID: {} and all its associated questions were permanently deleted", testId);
        return subjectId;
    }

    /**
     * Проверяет тест перед публикацией.
     * <p>
     * Вызывает внутреннюю логику проверки наличия контента и актуальности дедлайнов.
     *
     * @param testId идентификатор проверяемого теста.
     * @return список строк с описанием ошибок (пустой, если тест готов).
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional(readOnly = true)
    public List<String> validateTestForPublishing(Long testId) {
        log.info("Validating test ID: {} for publishing requirements", testId);
        Test test = testRepository.findById(testId).orElseThrow();
        return checkTestPublishingRules(test.getQuestions(), test.getDeadline());
    }

    /**
     * Меняет статус видимости теста (Черновик/Опубликован).
     * <p>
     *
     * @param testId    идентификатор теста.
     * @param newStatus новый статус публикации.
     * @return идентификатор предмета для редиректа.
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional
    public Long changeTestStatus(Long testId, ContentStatus newStatus) {
        Test test = testRepository.findById(testId).orElseThrow();
        test.setStatus(newStatus);
        testRepository.save(test);

        log.info("Visibility of test ID: {} was successfully updated to {}", testId, newStatus);
        return test.getSubject().getId();
    }

    /**
     * Изменяет тип значимости теста (обязательный или дополнительный).
     * <p>
     *
     * @param testId      идентификатор теста.
     * @param isMandatory флаг обязательности.
     * @return идентификатор предмета для редиректа.
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional
    public Long changeTestMandatoryStatus(Long testId, Boolean isMandatory) {
        Test test = testRepository.findById(testId).orElseThrow();
        test.setIsMandatory(isMandatory != null ? isMandatory : true);
        testRepository.save(test);

        log.info("Mandatory status of test ID: {} changed to {}", testId, isMandatory);
        return test.getSubject().getId();
    }

    /**
     * Агрегирует статистику успеваемости по конкретному тесту.
     * <p>
     * Загружает все попытки сдачи теста, группирует их по студентам,
     * определяет лучший балл для каждого студента и формирует сводный отчет.
     *
     * @param testId идентификатор теста.
     * @return заполненный объект TestStatsDto со списком результатов.
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional(readOnly = true)
    public TestStatsDto getTestStats(Long testId) {
        log.debug("Compiling performance statistics for test ID: {}", testId);
        Test test = testRepository.findById(testId).orElseThrow();

        List<StudentResultDto> results = testAttemptRepository.findByTestIdAndIsCompletedTrue(testId).stream()
                .collect(Collectors.groupingBy(TestAttempt::getStudent)).entrySet().stream()
                .map(entry -> {
                    User student = entry.getKey();
                    List<TestAttempt> attempts = entry.getValue();
                    StudentResultDto resultDto = new StudentResultDto();
                    resultDto.setStudentId(student.getId());
                    resultDto.setStudentName(student.getFullName());
                    resultDto.setGroupName(student.getGroup() != null ? student.getGroup().getGroupName() : "Вне группы");
                    resultDto.setBestScore(attempts.stream().map(TestAttempt::getScore).max(Float::compare).orElse(0f));
                    resultDto.setAttemptsCount(attempts.size());
                    resultDto.setLastAttemptDate(attempts.stream().map(TestAttempt::getEndTime).max(LocalDateTime::compareTo).orElse(null));
                    return resultDto;
                }).sorted((a, b) -> Float.compare(b.getBestScore(), a.getBestScore())).collect(Collectors.toList());

        TestStatsDto statsModel = new TestStatsDto();
        statsModel.setTestId(testId);
        statsModel.setSubjectId(test.getSubject().getId());
        statsModel.setTestTitle(test.getTitle());
        statsModel.setResults(results);

        log.info("Statistics generated for test ID: {}. Unique students participated: {}", testId, results.size());
        return statsModel;
    }

    /**
     * Внутренний метод с общей логикой проверок контента и дедлайнов теста.
     * <p>
     * Убеждается, что тест имеет вопросы, у закрытых вопросов есть ответы,
     * а дедлайн установлен корректно в будущем (минимум 24 часа).
     *
     * @param questions список вопросов теста.
     * @param deadline  установленный дедлайн.
     * @return список ошибок валидации (если есть).
     */
    List<String> checkTestPublishingRules(List<Question> questions, LocalDateTime deadline) {
        List<String> errors = new ArrayList<>();

        if (questions.isEmpty()) {
            errors.add("Нельзя опубликовать тест без вопросов.");
        }

        for (Question question : questions) {
            for (String error : questionTypes.validate(question.getContent())) {
                errors.add("Вопрос «" + question.getText() + "»: " + error);
            }
        }

        if (deadline != null) {
            if (deadline.isBefore(LocalDateTime.now().plusHours(24))) {
                errors.add("Для публикации дедлайн сдачи должен быть установлен минимум на 24 часа вперед от текущего времени.");
            }
        }

        if (!errors.isEmpty()) {
            log.warn("Test validation for publishing failed. Found {} issues", errors.size());
        }
        return errors;
    }
}
