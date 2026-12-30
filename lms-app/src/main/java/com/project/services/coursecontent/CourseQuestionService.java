package com.project.services.coursecontent;

import com.project.dto.api.QuestionEditDto;
import com.project.dto.api.QuestionFormDto;
import com.project.dto.course.tests.AnswerOptionDto;
import com.project.dto.course.tests.QuestionDto;
import com.project.models.Question;
import com.project.models.Test;
import com.project.repositories.QuestionRepository;
import com.project.repositories.TestRepository;
import com.project.services.question.QuestionFormMapper;
import com.project.services.question.QuestionImportException;
import com.project.services.question.QuestionImportReader;
import com.project.services.question.QuestionTypes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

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

    private static final int MAX_POINTS = 100;

    private final QuestionRepository questionRepository;
    private final TestRepository testRepository;
    private final CourseDashboardService courseDashboardService;
    private final QuestionTypes questionTypes;
    private final QuestionFormMapper formMapper;
    private final QuestionImportReader importReader;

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
     * Правила для каждого вида вопроса задаёт его обработчик.
     *
     * @param dto данные вопроса из веб-формы.
     * @return список ошибок валидации.
     */
    public List<String> validateQuestionDto(QuestionDto dto) {
        if (dto.getType() == null) {
            return List.of("Выберите тип вопроса.");
        }
        List<String> errors = questionTypes.validate(formMapper.toContent(dto));

        if (!errors.isEmpty()) {
            log.warn("Question logic validation failed for test ID: {}. Issues: {}", dto.getTestId(), errors);
        }
        return errors;
    }

    /**
     * Создает новый вопрос теста.
     *
     * @param dto данные нового вопроса.
     * @throws NoSuchElementException если целевой тест не найден.
     */
    @Transactional
    public void createQuestion(QuestionDto dto) {
        log.debug("Creating new question for test ID: {}", dto.getTestId());
        Test test = testRepository.findById(dto.getTestId()).orElseThrow();

        questionRepository.save(toQuestion(dto, test));
        log.info("Successfully added new question (Type: {}) to test ID: {}", dto.getType(), dto.getTestId());
    }

    /**
     * Добавляет в тест вопросы из JSON-файла: либо все, либо ни одного. Сам файл не хранится.
     *
     * @param testId идентификатор теста; права на него проверяет вызывающий код.
     * @param json   содержимое файла.
     * @return количество добавленных вопросов.
     * @throws QuestionImportException если в файле есть ошибки.
     */
    @Transactional(rollbackFor = QuestionImportException.class)
    public int importQuestions(Long testId, byte[] json) throws QuestionImportException {
        List<QuestionDto> forms = importReader.read(json);
        Test test = testRepository.findById(testId).orElseThrow();

        questionRepository.saveAll(forms.stream().map(form -> toQuestion(form, test)).toList());
        log.info("Imported {} questions to test ID: {}", forms.size(), testId);
        return forms.size();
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
        Question question = questionRepository.findById(questionId).orElseThrow();

        QuestionDto dto = new QuestionDto();
        dto.setId(question.getId());
        dto.setTestId(question.getTest().getId());
        dto.setSubjectId(question.getTest().getSubject().getId());
        dto.setText(question.getText());
        dto.setPoints(question.getPoints());
        formMapper.fillForm(dto, question.getContent());

        return dto;
    }

    /**
     * Обновляет вопрос. Начатые и завершённые попытки хранят его копию и не меняются.
     *
     * @param dto обновленные данные вопроса.
     * @return идентификатор теста, которому принадлежит вопрос.
     * @throws NoSuchElementException если обновляемый вопрос не найден.
     */
    @Transactional
    public Long updateQuestion(QuestionDto dto) {
        log.debug("Updating question metadata for question ID: {}", dto.getId());
        Question question = questionRepository.findById(dto.getId()).orElseThrow();

        question.setText(dto.getText());
        question.setPoints(dto.getPoints());
        question.setContent(formMapper.toContent(dto));

        questionRepository.save(question);
        log.info("Question ID: {} and its answer options were successfully updated", dto.getId());
        return question.getTest().getId();
    }

    /**
     * Удаляет вопрос. В попытках остаётся его копия.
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

    /**
     * Вопрос для формы приложения.
     *
     * @throws NoSuchElementException если вопроса нет.
     */
    @Transactional(readOnly = true)
    public QuestionEditDto getQuestion(Long questionId) {
        QuestionDto dto = getQuestionEditDto(questionId);
        return new QuestionEditDto(dto.getId(), dto.getTestId(), formMapper.toApiForm(dto));
    }

    /**
     * Создаёт вопрос из формы приложения.
     *
     * @return идентификатор нового вопроса.
     * @throws IllegalArgumentException если вопрос заполнен неверно; сообщение можно показать пользователю.
     */
    @Transactional
    public Long createQuestion(Long testId, QuestionFormDto form) {
        QuestionDto dto = toCheckedDto(form);
        return questionRepository.save(toQuestion(dto, testRepository.findById(testId).orElseThrow())).getId();
    }

    /**
     * Сохраняет вопрос из формы приложения.
     *
     * @throws IllegalArgumentException если вопрос заполнен неверно; сообщение можно показать пользователю.
     */
    @Transactional
    public void updateQuestion(Long questionId, QuestionFormDto form) {
        QuestionDto dto = toCheckedDto(form);
        dto.setId(questionId);
        updateQuestion(dto);
    }

    private QuestionDto toCheckedDto(QuestionFormDto form) {
        List<String> errors = new ArrayList<>();
        if (form.text() == null || form.text().isBlank()) {
            errors.add("Введите текст вопроса.");
        }
        if (form.points() < 1 || form.points() > MAX_POINTS) {
            errors.add("Баллы должны быть от 1 до " + MAX_POINTS + ".");
        }
        QuestionDto dto = formMapper.toWebForm(form);
        errors.addAll(validateQuestionDto(dto));
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join(" ", errors));
        }
        return dto;
    }

    private Question toQuestion(QuestionDto dto, Test test) {
        return Question.builder()
                .text(dto.getText())
                .points(dto.getPoints())
                .content(formMapper.toContent(dto))
                .test(test)
                .build();
    }
}
