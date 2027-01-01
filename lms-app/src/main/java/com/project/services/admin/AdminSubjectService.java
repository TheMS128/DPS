package com.project.services.admin;

import com.project.dto.admin.subject.CreateSubjectDto;
import com.project.dto.admin.subject.EditSubjectDto;
import com.project.models.Group;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.SubjectType;
import com.project.repositories.GroupRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import com.project.services.coursecontent.CourseSectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Сервис административной панели для управления учебными предметами.
 * <p>
 * Управляет метаданными курсов, валидацией готовности контента к публикации,
 * распределением прав доступа (преподаватели и группы) и каскадным удалением.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminSubjectService {

    private final SubjectRepository subjectRepository;
    private final CourseSectionService sectionService;
    private final UserRepository userRepository;
    private final GroupRepository groupRepository;

    /**
     * Получает полный список всех учебных предметов (курсов).
     * <p>
     * Возвращает все предметы без учета статуса их публикации,
     * отсортированные по названию в алфавитном порядке.
     *
     * @return список всех предметов.
     */
    @Transactional(readOnly = true)
    public List<Subject> getAllSubjects() {
        log.debug("Fetching all subjects");
        return subjectRepository.findAllByOrderByTitleAsc();
    }

    /**
     * Выполняет поиск предметов по вхождению текста в название или описание.
     * <p>
     * Если строка поиска пуста, возвращает полный список предметов.
     * Иначе выполняет поиск в репозитории с игнорированием регистра символов.
     *
     * @param searchString текст для поиска.
     * @return список найденных учебных предметов.
     */
    @Transactional(readOnly = true)
    public List<Subject> searchSubjects(String searchString) {
        if (searchString == null || searchString.isBlank()) {
            return getAllSubjects();
        }
        log.info("Searching for subjects by string: '{}'", searchString);
        return subjectRepository.findByTitleContainingIgnoreCaseOrDescriptionContainingIgnoreCase(searchString.trim(), searchString.trim());
    }

    /**
     * Удаляет учебный предмет (курс) и весь связанный с ним контент.
     * <p>
     * Благодаря каскадным связям в JPA-модели Subject, метод автоматически
     * удаляет дочерние лекции, тесты и лабы, а также чистит Many-to-Many таблицы связи.
     *
     * @param id идентификатор удаляемого предмета.
     * @throws RuntimeException если при удалении возникла системная ошибка БД.
     */
    @Transactional
    public void deleteSubject(Long id) {
        log.info("Initiating deletion of subject ID: {}", id);
        try {
            Subject subject = subjectRepository.findById(id).orElseThrow();
            subjectRepository.delete(subject);
            log.info("Successfully deleted subject ID: {} and all its cascading relations", id);
        } catch (Exception e) {
            log.error("Failed to delete subject ID: {}. Error: {}", id, e.getMessage());
            throw new RuntimeException("Failed to delete subject", e);
        }
    }

    /**
     * Подготавливает DTO для формы редактирования метаданных и связей учебного курса.
     * <p>
     * Преобразует сущность Subject в объект передачи данных, конвертируя коллекции
     * преподавателей и групп в простые списки их идентификаторов для UI-формы.
     *
     * @param id идентификатор предмета.
     * @return заполненный объект EditSubjectDto.
     * @throws java.util.NoSuchElementException если предмет не найден в базе.
     */
    @Transactional(readOnly = true)
    public EditSubjectDto getSubjectEditDto(Long id) {
        log.debug("Fetching edit DTO for subject ID: {}", id);
        Subject subject = subjectRepository.findById(id).orElseThrow();
        return EditSubjectDto.builder()
                .id(subject.getId())
                .title(subject.getTitle())
                .description(subject.getDescription())
                .status(subject.getStatus())
                .subjectType(subject.getSubjectType())
                .assessmentType(subject.getAssessmentType())
                .selectedTeacherIds(subject.getTeachers().stream().map(User::getId).collect(Collectors.toList()))
                .selectedGroupIds(subject.getEnrolledGroups().stream().map(Group::getId).collect(Collectors.toList()))
                .build();
    }

    /**
     * Регистрирует новый предмет в системе и устанавливает первичные права доступа.
     * <p>
     * Создает сущность предмета со статусом HIDDEN по умолчанию. После создания
     * вызывает внутренний метод для связывания курса с преподавателями и группами.
     *
     * @param dto данные из формы создания предмета.
     * @return идентификатор созданного предмета.
     */
    @Transactional
    public Long createSubject(CreateSubjectDto dto) {
        log.info("Creating new subject with title: '{}', Type: {}, Assessment: {}",
                dto.getTitle(), dto.getSubjectType(), dto.getAssessmentType());

        Subject subject = Subject.builder()
                .title(dto.getTitle())
                .description(dto.getDescription())
                .subjectType(dto.getSubjectType())
                .assessmentType(dto.getAssessmentType())
                .status(ContentStatus.HIDDEN)
                .teachers(new HashSet<>())
                .enrolledGroups(new HashSet<>())
                .build();

        updateSubjectLinks(subject, dto.getSelectedTeacherIds(), dto.getSelectedGroupIds());
        subjectRepository.save(subject);
        sectionService.createDefaultSections(subject);
        log.info("Subject successfully created with ID: {}", subject.getId());
        return subject.getId();
    }

    /**
     * Обновляет параметры существующего учебного курса с проверкой бизнес-логики.
     * <p>
     * Применяет изменения текстовых полей и связей доступа. Перед сохранением
     * прогоняет параметры через валидатор совместимости типа дисциплины и формы контроля.
     *
     * @param dto объект с обновленными данными предмета.
     * @throws java.util.NoSuchElementException если предмет не найден.
     */
    @Transactional
    public void updateSubject(EditSubjectDto dto) {
        enforceAssessmentLogic(dto.getSubjectType(), dto.getAssessmentType(),
                fixedType -> dto.setAssessmentType(fixedType));

        log.info("Updating subject metadata for ID: {}", dto.getId());
        Subject subject = subjectRepository.findById(dto.getId()).orElseThrow();

        subject.setTitle(dto.getTitle());
        subject.setDescription(dto.getDescription());
        subject.setStatus(dto.getStatus());
        subject.setSubjectType(dto.getSubjectType());
        subject.setAssessmentType(dto.getAssessmentType());

        updateSubjectLinks(subject, dto.getSelectedTeacherIds(), dto.getSelectedGroupIds());
        subjectRepository.save(subject);
        log.info("Subject ID: {} successfully updated", dto.getId());
    }

    /**
     * Приватный метод для синхронизации связей предмета с лекторами и студентами.
     * <p>
     * Очищает старые Many-to-Many связи курса и заполняет их свежими сущностями,
     * извлеченными из репозиториев по предоставленным спискам ID.
     *
     * @param s    сущность обновляемого предмета.
     * @param tIds список UUID преподавателей.
     * @param gIds список ID учебных групп.
     */
    private void updateSubjectLinks(Subject s, List<String> tIds, List<Long> gIds) {
        s.getTeachers().clear();
        if (tIds != null && !tIds.isEmpty()) {
            s.getTeachers().addAll(userRepository.findAllById(tIds));
        }

        s.getEnrolledGroups().clear();
        if (gIds != null && !gIds.isEmpty()) {
            s.getEnrolledGroups().addAll(groupRepository.findAllById(gIds));
        }
        log.debug("Subject links updated. Teachers: {}, Groups: {}", s.getTeachers().size(), s.getEnrolledGroups().size());
    }

    /**
     * Изменяет статус видимости учебного предмета для студентов (Публикация/Скрытие).
     * <p>
     * Применяется для быстрого переключения статуса предмета без полной формы редактирования.
     *
     * @param subjectId идентификатор целевого предмета.
     * @param newStatus новый статус (PUBLISHED или HIDDEN).
     */
    @Transactional
    public void changeSubjectStatus(Long subjectId, ContentStatus newStatus) {
        log.info("Changing status of subject ID: {} to {}", subjectId, newStatus);
        subjectRepository.findById(subjectId).ifPresentOrElse(s -> {
            s.setStatus(newStatus);
            subjectRepository.save(s);
            log.info("Status of subject ID: {} successfully changed to {}", subjectId, newStatus);
        }, () -> log.warn("Status change failed: subject ID: {} not found", subjectId));
    }

    /**
     * Проверяет готовность учебного курса к публикации (переходу в статус PUBLISHED).
     * <p>
     * Осуществляет проверку наличия лекций, тестов, лабораторных работ с описаниями,
     * а также строго контролирует, чтобы сумма максимальных баллов за обязательные
     * тесты и лабы составляла ровно 100.
     *
     * @param subjectId идентификатор проверяемого предмета.
     * @return список текстовых описаний найденных нарушений. При успешной проверке список пуст.
     * @throws java.util.NoSuchElementException если предмет не найден.
     */
    @Transactional(readOnly = true)
    public List<String> validateSubjectForPublishing(Long subjectId) {
        log.info("Validating subject ID: {} for publishing requirements", subjectId);
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        List<String> errors = new ArrayList<>();

        if (subject.getLectures() == null || subject.getLectures().isEmpty()) {
            errors.add("Предмет должен содержать минимум одну лекцию");
        }
        if (subject.getTests() == null || subject.getTests().isEmpty()) {
            errors.add("Предмет должен содержать минимум один тест");
        }
        if (subject.getLabWorks() == null || subject.getLabWorks().isEmpty()) {
            errors.add("Предмет должен содержать минимум одну лабораторную работу");
        } else {
            for (LabWork lab : subject.getLabWorks()) {
                boolean hasDescription = lab.getDescription() != null && !lab.getDescription().trim().isEmpty();
                boolean hasAttachments = lab.getAttachments() != null && !lab.getAttachments().isEmpty();
                if (!hasDescription && !hasAttachments) {
                    errors.add("Лабораторная работа '" + lab.getTitle() + "' должна содержать описание или методичку.");
                }
            }
        }

        if (!errors.isEmpty()) {
            return errors;
        }

        int mandatoryLabsScore = subject.getLabWorks().stream()
                .filter(lab -> lab.getIsMandatory() == null || lab.getIsMandatory())
                .mapToInt(LabWork::getMaxScore)
                .sum();

        int mandatoryTestsScore = subject.getTests().stream()
                .filter(test -> test.getIsMandatory() == null || test.getIsMandatory())
                .mapToInt(test -> {
                    if (test.getQuestions() == null) {
                        return 0;
                    }
                    return test.getQuestions().stream()
                            .mapToInt(q -> q.getPoints() != null ? Math.round(q.getPoints()) : 0)
                            .sum();
                })
                .sum();

        int totalCourseScore = mandatoryLabsScore + mandatoryTestsScore;

        if (totalCourseScore != 100) {
            errors.add(String.format("Сумма баллов за ОБЯЗАТЕЛЬНЫЕ задания: %d (Лабы: %d, Тесты: %d). Должно быть ровно 100.",
                    totalCourseScore, mandatoryLabsScore, mandatoryTestsScore));
        }

        return errors;
    }

    /**
     * Пакетно обновляет список учебных групп, допущенных к прохождению предмета.
     * <p>
     * Быстрый метод для переназначения прав доступа прямо из таблиц UI,
     * минуя загрузку полной формы редактирования курса.
     *
     * @param subjectId идентификатор предмета.
     * @param groupIds  актуальный список идентификаторов групп для допуска.
     * @throws java.util.NoSuchElementException если предмет не найден.
     */
    @Transactional
    public void updateSubjectGroups(Long subjectId, List<Long> groupIds) {
        List<Long> safeGroupIds = groupIds == null ? Collections.emptyList() : groupIds;
        log.info("Bulk updating groups for subject ID: {}. Target group count: {}", subjectId, safeGroupIds.size());

        Subject subject = subjectRepository.findById(subjectId).orElseThrow();

        subject.getEnrolledGroups().clear();
        if (!safeGroupIds.isEmpty()) {
            subject.getEnrolledGroups().addAll(groupRepository.findAllById(safeGroupIds));
        }

        subjectRepository.save(subject);
        log.info("Successfully synchronized groups for subject ID: {}", subjectId);
    }

    /**
     * Пакетно обновляет список преподавателей, обладающих правами управления предметом.
     * <p>
     * Быстрый метод переназначения лекторов, заменяющий текущий список учителей курса
     * новым предоставленным набором идентификаторов.
     *
     * @param subjectId  идентификатор предмета.
     * @param teacherIds список уникальных идентификаторов (UUID) преподавателей.
     * @throws java.util.NoSuchElementException если предмет не найден.
     */
    @Transactional
    public void updateSubjectTeachers(Long subjectId, List<String> teacherIds) {
        List<String> safeTeacherIds = teacherIds == null ? Collections.emptyList() : teacherIds;
        log.info("Bulk updating teachers for subject ID: {}. Target teacher count: {}", subjectId, safeTeacherIds.size());

        Subject subject = subjectRepository.findById(subjectId).orElseThrow();

        subject.getTeachers().clear();
        if (!safeTeacherIds.isEmpty()) {
            subject.getTeachers().addAll(userRepository.findAllById(safeTeacherIds));
        }

        subjectRepository.save(subject);
        log.info("Successfully synchronized teachers for subject ID: {}", subjectId);
    }

    /**
     * Изменяет тип учебной дисциплины (Стандартная, Практика, Курсовая и т.д.).
     * <p>
     * Вызывает метод проверки совместимости. Если новый тип несовместим с текущей
     * формой экзамена, она автоматически понижается (fallback) до дифференцированного зачета.
     *
     * @param subjectId идентификатор предмета.
     * @param newType   новый целевой тип дисциплины.
     */
    @Transactional
    public void changeSubjectType(Long subjectId, SubjectType newType) {
        log.info("Changing subject type for ID: {} to {}", subjectId, newType);
        subjectRepository.findById(subjectId).ifPresentOrElse(s -> {
            s.setSubjectType(newType);

            enforceAssessmentLogic(newType, s.getAssessmentType(), fixedType -> {
                log.info("Downgrading assessment from EXAM to DIFF_CREDIT for subject ID: {} to maintain data integrity", subjectId);
                s.setAssessmentType(fixedType);
            });

            subjectRepository.save(s);
            log.info("Subject type of ID: {} successfully changed to {}", subjectId, newType);
        }, () -> log.warn("Subject type change failed: subject ID: {} not found", subjectId));
    }

    /**
     * Изменяет форму итогового контроля (Экзамен, Зачет) для учебного предмета.
     * <p>
     * Защищает базу от внесения нелогичных комбинаций: не позволяет установить
     * форму контроля "Экзамен" для нестандартных (например, практических) дисциплин.
     *
     * @param subjectId идентификатор предмета.
     * @param newType   новая целевая форма контроля.
     * @throws IllegalArgumentException если запрошенная форма контроля недопустима для типа предмета.
     */
    @Transactional
    public void changeAssessmentType(Long subjectId, AssessmentType newType) {
        log.info("Changing assessment type for subject ID: {} to {}", subjectId, newType);
        subjectRepository.findById(subjectId).ifPresentOrElse(s -> {

            if (newType == AssessmentType.EXAM && s.getSubjectType() != SubjectType.STANDARD) {
                log.warn("Data integrity violation attempt! Cannot set EXAM for non-standard subject ID: {}", subjectId);
                throw new IllegalArgumentException("Экзамен доступен только для стандартных дисциплин.");
            }

            s.setAssessmentType(newType);
            subjectRepository.save(s);
            log.info("Assessment type of subject ID: {} successfully changed to {}", subjectId, newType);
        }, () -> log.warn("Assessment type change failed: subject ID: {} not found", subjectId));
    }

    /**
     * Приватный метод обеспечения целостности бизнес-правил аттестации.
     * <p>
     * Выявляет несовместимость статуса EXAM (Экзамен) с нестандартными предметами
     * и активирует переданную fallback-функцию для понижения статуса.
     *
     * @param subjectType    текущий или планируемый тип предмета.
     * @param assessmentType текущая форма итогового контроля.
     * @param fallbackAction callback-функция для исправления некорректного статуса аттестации.
     */
    private void enforceAssessmentLogic(SubjectType subjectType,
                                        AssessmentType assessmentType,
                                        java.util.function.Consumer<AssessmentType> fallbackAction) {
        if (assessmentType == AssessmentType.EXAM && subjectType != SubjectType.STANDARD) {
            log.warn("Invalid combination detected: SubjectType={}, AssessmentType={}. Forcing fallback.", subjectType, assessmentType);
            fallbackAction.accept(AssessmentType.DIFF_CREDIT);
        }
    }
}
