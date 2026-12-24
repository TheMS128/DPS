package com.project.services.coursecontent;

import com.project.dto.subjects.CourseContentDto;
import com.project.models.Group;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.repositories.GroupRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

/**
 * Сервис управления главными метаданными учебного курса.
 * <p>
 * Обеспечивает бизнес-логику проверки базовых прав доступа, формирования дашборда предмета,
 * привязки учебных групп и финальной комплексной валидации курса перед его публикацией.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseDashboardService {

    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final GroupRepository groupRepository;

    /**
     * Проверяет права доступа пользователя к управлению предметом.
     * <p>
     * Выполняет проверку на наличие роли администратора или прямого закрепления предмета
     * за конкретным преподавателем в базе данных.
     *
     * @param subjectId идентификатор учебного предмета.
     * @param email     адрес электронной почты текущего пользователя.
     * @param isAdmin   флаг, указывающий на наличие роли администратора.
     * @return true, если доступ к предмету разрешен, иначе false.
     * @throws NoSuchElementException если пользователь с указанным email не найден.
     */
    @Transactional(readOnly = true)
    public boolean hasAccessBySubject(Long subjectId, String email, boolean isAdmin) {
        if (isAdmin) {
            log.debug("Access granted to subject ID: {} for administrator: {}", subjectId, email);
            return true;
        }
        User user = userRepository.findByEmail(email).orElseThrow();
        boolean hasAccess = subjectRepository.existsByIdAndTeachersContaining(subjectId, user);

        if (!hasAccess) {
            log.warn("Access denied to subject ID: {} for user: {}", subjectId, email);
        }
        return hasAccess;
    }

    /**
     * Формирует DTO с полным описанием контента предмета.
     * <p>
     * Агрегирует статистику по количеству лекций, тестов, лабораторных работ и
     * формирует списки закрепленных за курсом академических групп.
     *
     * @param subjectId идентификатор учебного предмета.
     * @return заполненный объект CourseContentDto.
     * @throws NoSuchElementException если предмет не найден в базе данных.
     */
    @Transactional(readOnly = true)
    public CourseContentDto getCourseContentDto(Long subjectId) {
        log.debug("Mapping content data to DTO for subject ID: {}", subjectId);
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();

        CourseContentDto contentModel = new CourseContentDto();
        contentModel.setId(subject.getId());
        contentModel.setTitle(subject.getTitle());
        contentModel.setStatus(subject.getStatus());
        contentModel.setSubjectType(subject.getSubjectType());
        contentModel.setAssessmentType(subject.getAssessmentType());
        contentModel.setLecturesCount(subject.getLectures().size());
        contentModel.setTestsCount(subject.getTests().size());
        contentModel.setLabsCount(subject.getLabWorks() != null ? subject.getLabWorks().size() : 0);
        contentModel.setAllGroups(groupRepository.findAllByOrderByGroupNameAsc());
        contentModel.setSelectedGroupIds(subject.getEnrolledGroups().stream().map(Group::getId).collect(Collectors.toList()));

        return contentModel;
    }

    /**
     * Находит учебный предмет по его идентификатору.
     * <p>
     * Выполняет базовый запрос к репозиторию для получения сущности Subject.
     *
     * @param subjectId идентификатор предмета.
     * @return найденная сущность Subject.
     * @throws NoSuchElementException если предмет не найден.
     */
    @Transactional(readOnly = true)
    public Subject getSubjectById(Long subjectId) {
        log.debug("Fetching subject entity for ID: {}", subjectId);
        return subjectRepository.findById(subjectId).orElseThrow();
    }

    /**
     * Валидирует контент предмета перед его публикацией.
     * <p>
     * Проверяет наличие обязательных лекций, тестов и лабораторных работ с описаниями.
     * Строго контролирует, чтобы сумма баллов за обязательные задания равнялась 100.
     *
     * @param subjectId идентификатор проверяемого предмета.
     * @return список строк с описанием ошибок (пустой список, если ошибок нет).
     * @throws NoSuchElementException если предмет не найден.
     */
    @Transactional(readOnly = true)
    public List<String> validateSubjectForPublishing(Long subjectId) {
        log.info("Validating subject ID: {} for publishing requirements", subjectId);
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        List<String> errors = new ArrayList<>();

        if (subject.getLectures() == null || subject.getLectures().isEmpty()) {
            errors.add("Предмет должен содержать минимум одну лекцию.");
        }
        if (subject.getTests() == null || subject.getTests().isEmpty()) {
            errors.add("Предмет должен содержать минимум один тест.");
        }
        if (subject.getLabWorks() == null || subject.getLabWorks().isEmpty()) {
            errors.add("Предмет должен содержать минимум одну лабораторную работу.");
        } else {
            for (LabWork lab : subject.getLabWorks()) {
                boolean hasDescription = lab.getDescription() != null && !lab.getDescription().trim().isEmpty();
                boolean hasAttachments = lab.getAttachments() != null && !lab.getAttachments().isEmpty();
                if (!hasDescription && !hasAttachments) {
                    errors.add("Лабораторная работа '" + lab.getTitle() + "' должна содержать описание или прикрепленные материалы.");
                }
            }
        }

        if (!errors.isEmpty()) {
            log.warn("Validation failed for subject ID: {} due to missing basic content", subjectId);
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
            log.warn("Validation failed for subject ID: {}. Total mandatory score is {} instead of 100", subjectId, totalCourseScore);
            errors.add(String.format("Сумма баллов за ОБЯЗАТЕЛЬНЫЕ задания: %d (Лабы: %d, Тесты: %d). Лимит строго: 100",
                    totalCourseScore, mandatoryLabsScore, mandatoryTestsScore));
        }

        return errors;
    }

    /**
     * Обновляет статус видимости предмета в базе данных.
     * <p>
     * Переключает состояние предмета между черновиком и опубликованным курсом.
     *
     * @param subjectId идентификатор предмета.
     * @param status    новый статус публикации.
     * @throws NoSuchElementException если предмет не найден.
     */
    @Transactional
    public void changeSubjectStatus(Long subjectId, ContentStatus status) {
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        subject.setStatus(status);
        subjectRepository.save(subject);
        log.info("Status for subject ID: {} was successfully updated to {}", subjectId, status);
    }

    /**
     * Сохраняет привязку учебных групп к предмету.
     * <p>
     * Очищает текущие связи предмета с группами и устанавливает новые
     * на основе переданного списка идентификаторов.
     *
     * @param subjectId        идентификатор учебного предмета.
     * @param selectedGroupIds список идентификаторов привязываемых учебных групп.
     * @throws NoSuchElementException если предмет не найден.
     */
    @Transactional
    public void updateSubjectGroups(Long subjectId, List<Long> selectedGroupIds) {
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        subject.getEnrolledGroups().clear();

        if (selectedGroupIds != null && !selectedGroupIds.isEmpty()) {
            subject.getEnrolledGroups().addAll(groupRepository.findAllById(selectedGroupIds));
        }

        subjectRepository.save(subject);
        log.info("Groups enrollment updated for subject ID: {}. Total groups assigned: {}",
                subjectId, selectedGroupIds != null ? selectedGroupIds.size() : 0);
    }
}
