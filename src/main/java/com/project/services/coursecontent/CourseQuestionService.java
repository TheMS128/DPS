package com.project.services.coursecontent;

import com.project.dto.course.tests.AnswerOptionDto;
import com.project.dto.course.tests.QuestionDto;
import com.project.models.AnswerOption;
import com.project.models.Question;
import com.project.models.Test;
import com.project.repositories.QuestionRepository;
import com.project.repositories.TestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

import static com.project.models.enums.QuestionType.*;

/**
 * Сервис управления тестовыми вопросами.
 * <p>
 * Обеспечивает создание, валидацию логики и редактирование вопросов
 * и соответствующих им вариантов ответов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseQuestionService {

    private final QuestionRepository questionRepository;
    private final TestRepository testRepository;
    private final CourseDashboardService courseDashboardService;

    /**
     * Проверяет права доступа к вопросу через структуру теста и предмета.
     * <p>
     *
     * @param questionId идентификатор вопроса.
     * @param email      email пользователя.
     * @param isAdmin    флаг администратора.
     * @return true, если доступ разрешен, иначе false.
     * @throws NoSuchElementException если вопрос не найден.
     */
    @Transactional(readOnly = true)
    public boolean hasAccessByQuestion(Long questionId, String email, boolean isAdmin) {
        log.debug("Verifying access rights for question ID: {}", questionId);
        Question question = questionRepository.findById(questionId).orElseThrow();
        return courseDashboardService.hasAccessBySubject(question.getTest().getSubject().getId(), email, isAdmin);
    }

    /**
     * Инициализирует DTO для создания нового вопроса с пустыми вариантами ответов.
     * <p>
     * Создает шаблон с двумя пустыми опциями для быстрого старта преподавателя.
     *
     * @param testId идентификатор теста.
     * @return пустой шаблон QuestionDto.
     * @throws NoSuchElementException если тест не найден.
     */
    @Transactional(readOnly = true)
    public QuestionDto getNewQuestionDto(Long testId) {
        log.debug("Initializing new question DTO template for test ID: {}", testId);
        Test test = testRepository.findById(testId).orElseThrow();

        QuestionDto dto = new QuestionDto();
        dto.setTestId(testId);
        dto.setSubjectId(test.getSubject().getId());
        dto.setAnswers(new ArrayList<>(List.of(new AnswerOptionDto(), new AnswerOptionDto())));

        return dto;
    }

    /**
     * Проверяет логическую корректность вопроса перед сохранением.
     * <p>
     * Выявляет нарушения логики тестирования: отсутствие эталона у открытых вопросов
     * и неправильное количество отмеченных чекбоксов "Правильно" у закрытых.
     *
     * @param dto данные вопроса из веб-формы.
     * @return список ошибок валидации.
     */
    public List<String> validateQuestionDto(QuestionDto dto) {
        List<String> errors = new ArrayList<>();

        if (OPEN.equals(dto.getType())) {
            if (dto.getReferenceAnswer() == null || dto.getReferenceAnswer().trim().isEmpty()) {
                errors.add("Для открытого вопроса обязательно укажите эталонный ответ.");
            }
        } else {
            long correctAnswersCount = dto.getAnswers().stream().filter(AnswerOptionDto::isCorrect).count();
            if (SINGLE.equals(dto.getType()) && correctAnswersCount != 1) {
                errors.add("Для одиночного выбора требуется ровно 1 правильный ответ.");
            }
            if (MULTIPLE.equals(dto.getType()) && correctAnswersCount < 1) {
                errors.add("Для множественного выбора требуется минимум 1 правильный ответ.");
            }
        }

        if (!errors.isEmpty()) {
            log.warn("Question logic validation failed for test ID: {}. Issues: {}", dto.getTestId(), errors);
        }
        return errors;
    }

    /**
     * Создает новый вопрос и привязывает к нему варианты ответов.
     * <p>
     * Сохраняет текстовые метаданные и итерируется по коллекции ответов (если тип вопроса не OPEN),
     * создавая и привязывая сущности AnswerOption к вопросу.
     *
     * @param dto данные нового вопроса.
     * @throws NoSuchElementException если целевой тест не найден.
     */
    @Transactional
    public void createQuestion(QuestionDto dto) {
        log.debug("Creating new question for test ID: {}", dto.getTestId());
        Question question = Question.builder()
                .text(dto.getText())
                .type(dto.getType())
                .points(dto.getPoints())
                .referenceAnswer(OPEN.equals(dto.getType()) ? dto.getReferenceAnswer() : null)
                .test(testRepository.findById(dto.getTestId()).orElseThrow())
                .answerOptions(new ArrayList<>())
                .build();

        if (!OPEN.equals(dto.getType())) {
            for (int i = 0; i < dto.getAnswers().size(); i++) {
                AnswerOptionDto answerDto = dto.getAnswers().get(i);
                question.getAnswerOptions().add(AnswerOption.builder()
                        .text(answerDto.getText())
                        .isCorrect(answerDto.isCorrect())
                        .orderIndex(i)
                        .question(question)
                        .build());
            }
        }

        questionRepository.save(question);
        log.info("Successfully added new question (Type: {}) to test ID: {}", dto.getType(), dto.getTestId());
    }

    /**
     * Подготавливает данные вопроса и его ответов для формы редактирования.
     * <p>
     *
     * @param questionId идентификатор вопроса.
     * @return объект QuestionDto с заполненными вариантами ответов.
     */
    @Transactional(readOnly = true)
    public QuestionDto getQuestionEditDto(Long questionId) {
        log.debug("Fetching question data for editing. Question ID: {}", questionId);
        Question question = questionRepository.findByIdWithAnswers(questionId);

        QuestionDto dto = new QuestionDto();
        dto.setId(question.getId());
        dto.setTestId(question.getTest().getId());
        dto.setSubjectId(question.getTest().getSubject().getId());
        dto.setText(question.getText());
        dto.setType(question.getType());
        dto.setPoints(question.getPoints());
        dto.setReferenceAnswer(question.getReferenceAnswer());

        dto.setAnswers(question.getAnswerOptions().stream().map(o -> {
            AnswerOptionDto answerDto = new AnswerOptionDto();
            answerDto.setId(o.getId());
            answerDto.setText(o.getText());
            answerDto.setCorrect(o.getIsCorrect());
            return answerDto;
        }).collect(Collectors.toList()));

        return dto;
    }

    /**
     * Обновляет метаданные вопроса и полностью перезаписывает варианты ответов.
     * <p>
     * Очищает текущую коллекцию AnswerOptions и пересобирает её заново
     * на основе переданных в DTO данных.
     *
     * @param dto обновленные данные вопроса.
     * @throws NoSuchElementException если обновляемый вопрос не найден.
     */
    @Transactional
    public void updateQuestion(QuestionDto dto) {
        log.debug("Updating question metadata for question ID: {}", dto.getId());
        Question question = questionRepository.findById(dto.getId()).orElseThrow();

        question.setText(dto.getText());
        question.setType(dto.getType());
        question.setPoints(dto.getPoints());
        question.setReferenceAnswer(OPEN.equals(dto.getType()) ? dto.getReferenceAnswer() : null);

        question.getAnswerOptions().clear();

        if (!OPEN.equals(dto.getType())) {
            for (int i = 0; i < dto.getAnswers().size(); i++) {
                AnswerOptionDto answerDto = dto.getAnswers().get(i);
                question.getAnswerOptions().add(AnswerOption.builder()
                        .text(answerDto.getText())
                        .isCorrect(answerDto.isCorrect())
                        .orderIndex(i)
                        .question(question)
                        .build());
            }
        }

        questionRepository.save(question);
        log.info("Question ID: {} and its answer options were successfully updated", dto.getId());
    }

    /**
     * Удаляет вопрос и каскадно стирает все его варианты ответов.
     * <p>
     *
     * @param questionId идентификатор удаляемого вопроса.
     * @return идентификатор родительского теста для редиректа.
     * @throws NoSuchElementException если вопрос не найден.
     */
    @Transactional
    public Long deleteQuestion(Long questionId) {
        log.info("Initiating deletion of question ID: {}", questionId);
        Question question = questionRepository.findById(questionId).orElseThrow();
        Long testId = question.getTest().getId();

        questionRepository.delete(question);
        log.info("Question ID: {} was permanently removed from test ID: {}", questionId, testId);

        return testId;
    }
}
