package com.project.services.coursecontent;

import com.project.dto.api.ApiTime;
import com.project.dto.api.TestFormDto;
import com.project.dto.api.TestResultsDto;
import com.project.dto.api.TestResultsDto.StudentTestResultDto;
import com.project.dto.api.TestSettingsDto;
import com.project.dto.course.tests.StudentResultDto;
import com.project.dto.course.tests.TestDto;
import com.project.dto.course.tests.TestStatsDto;
import com.project.models.Test;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.repositories.TestAttemptRepository;
import com.project.repositories.TestRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Настройки теста для приложения. Правила публикации общие с веб-версией.
 * <p>
 * Права на тест проверяет вызывающий код.
 */
@Service
@RequiredArgsConstructor
public class TestEditorService {

    private final TestRepository testRepository;
    private final TestAttemptRepository attemptRepository;
    private final CourseTestService testService;
    private final CourseSectionService sectionService;

    /**
     * @throws NoSuchElementException если теста нет
     */
    @Transactional(readOnly = true)
    public TestSettingsDto getSettings(Long testId) {
        Test test = testRepository.findById(testId).orElseThrow();
        boolean published = isPublished(test);
        return new TestSettingsDto(test.getId(), test.getSubject().getId(),
                sectionService.getSectionId(CourseItemType.TEST, testId),
                test.getTitle(), ApiTime.toInstant(test.getDeadline()), test.getTimeLimitMinutes(), test.getMaxAttempts(),
                test.getIsMandatory(), published,
                published ? List.of() : testService.checkTestPublishingRules(test.getQuestions(), test.getDeadline()),
                test.getQuestions().stream()
                        .map(question -> new TestSettingsDto.QuestionSummaryDto(
                                question.getId(), question.getType(), question.getText(), question.getPoints()))
                        .toList());
    }

    /**
     * Лучший балл, число попыток и время последней попытки каждого студента, завершавшего тест.
     *
     * @throws NoSuchElementException если теста нет
     */
    @Transactional(readOnly = true)
    public TestResultsDto getResults(Long testId) {
        TestStatsDto stats = testService.getTestStats(testId);
        return new TestResultsDto(testId, stats.getSubjectId(), stats.getTestTitle(), stats.getResults().stream()
                .sorted(Comparator.comparing(StudentResultDto::getBestScore).reversed()
                        .thenComparing(StudentResultDto::getStudentName))
                .map(result -> new StudentTestResultDto(result.getStudentId(), result.getStudentName(),
                        result.getGroupName(), result.getBestScore(), result.getAttemptsCount(),
                        ApiTime.toInstant(result.getLastAttemptDate())))
                .toList());
    }

    /**
     * Создаёт скрытый тест. Опубликовать его сразу нельзя: в нём ещё нет вопросов.
     *
     * @return идентификатор нового теста
     * @throws IllegalArgumentException если форма заполнена неверно; сообщение можно показать пользователю
     * @throws IllegalStateException    если форма просит сразу опубликовать тест
     */
    @Transactional
    public Long create(Long subjectId, TestFormDto form) {
        TestDto dto = toDto(form);
        if (form.published()) {
            rejectPublication(testService.checkTestPublishingRules(List.of(), dto.getDeadline()));
        }
        dto.setSubjectId(subjectId);
        dto.setSectionId(form.sectionId());
        return testService.createTest(dto);
    }

    /**
     * Сохраняет настройки целиком.
     *
     * @throws IllegalArgumentException если форма заполнена неверно; сообщение можно показать пользователю
     * @throws IllegalStateException    если тест не готов к публикации; сообщение можно показать пользователю
     * @throws NoSuchElementException   если нет теста или раздела
     */
    @Transactional
    public void update(Long testId, TestFormDto form) {
        TestDto dto = toDto(form);
        dto.setId(testId);
        if (form.published()) {
            Test test = testRepository.findById(testId).orElseThrow();
            // Иначе у опубликованного теста с близким сроком нельзя было бы исправить даже название.
            boolean sameDeadline = isPublished(test)
                    && Objects.equals(ApiTime.toInstant(test.getDeadline()), form.deadline());
            rejectPublication(testService.checkTestPublishingRules(test.getQuestions(), sameDeadline ? null : dto.getDeadline()));
        }
        if (form.sectionId() != null) {
            sectionService.changeSection(CourseItemType.TEST, testId, form.sectionId());
        }
        testService.updateTest(dto);
    }

    /**
     * Удаляет тест вместе с вопросами.
     *
     * @throws IllegalStateException  если студенты уже начинали тест: вместе с ним пропали бы их баллы
     * @throws NoSuchElementException если теста нет
     */
    @Transactional
    public void delete(Long testId) {
        if (attemptRepository.existsByTestId(testId)) {
            throw new IllegalStateException("Удалить тест нельзя: студенты уже начинали его. Тест можно скрыть.");
        }
        testService.deleteTest(testId);
    }

    private static TestDto toDto(TestFormDto form) {
        TestDto dto = new TestDto();
        dto.setTitle(MaterialTitle.check(form.title(), "теста"));
        dto.setDeadline(ApiTime.toLocal(form.deadline()));
        dto.setTimeLimitMinutes(checkLimit(form.timeLimitMinutes(), "Ограничение времени"));
        dto.setMaxAttempts(checkLimit(form.maxAttempts(), "Число попыток"));
        dto.setIsMandatory(form.mandatory());
        dto.setStatus(form.published() ? ContentStatus.PUBLISHED : ContentStatus.HIDDEN);
        return dto;
    }

    private static @Nullable Integer checkLimit(@Nullable Integer value, String field) {
        if (value != null && value < 1) {
            throw new IllegalArgumentException(field + ": введите число от 1 или оставьте поле пустым.");
        }
        return value;
    }

    private static void rejectPublication(List<String> problems) {
        if (!problems.isEmpty()) {
            throw new IllegalStateException(String.join(" ", problems));
        }
    }

    private static boolean isPublished(Test test) {
        return test.getStatus() == ContentStatus.PUBLISHED;
    }
}
