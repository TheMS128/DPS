package com.project.services.gradebook;

import com.project.dto.api.GradebookDto;
import com.project.dto.api.GradebookDto.GradebookEntryDto;
import com.project.dto.subjects.AdjustGradeDto;
import com.project.dto.subjects.GradebookRowDto;
import com.project.dto.subjects.StudentGradeDto;
import com.project.models.Subject;
import com.project.models.SubjectGrade;
import com.project.models.User;
import com.project.repositories.GroupRepository;
import com.project.repositories.SubjectGradeRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Сервис для управления электронной ведомостью курса.
 * <p>
 * Отвечает за агрегацию результатов тестирования и лабораторных работ,
 * расчет итоговых баллов студентов, сохранение ручных корректировок от преподавателей
 * и электронное подписание (утверждение) итоговых оценок.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GradebookService {

    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final SubjectGradeRepository subjectGradeRepository;
    private final CourseProgressService progressService;

    /**
     * Генерирует электронную ведомость для указанного учебного предмета.
     * <p>
     * Собирает список всех студентов, прикрепленных к курсу через свои академические группы.
     * Для каждого студента рассчитывает текущий накопленный балл и применяет ручные
     * корректировки, если они были сохранены ранее.
     *
     * @param subjectId идентификатор учебного предмета.
     * @return список DTO-строк электронной ведомости, готовых для отображения.
     * @throws NoSuchElementException если предмет с указанным ID не найден в базе данных.
     */
    @Transactional(readOnly = true)
    public List<GradebookRowDto> getGradebookRows(Long subjectId) {
        log.debug("Initiating gradebook generation for subject ID: {}", subjectId);

        Subject subject = subjectRepository.findById(subjectId).orElseThrow(() -> {
            log.warn("Subject ID: {} not found during gradebook generation", subjectId);
            return new NoSuchElementException("Учебный предмет не найден.");
        });

        log.debug("Fetching enrolled students for subject ID: {}", subjectId);
        List<User> students = groupRepository.findAllBySubjectsContaining(subject).stream()
                .flatMap(group -> group.getStudents().stream())
                .distinct()
                .toList();

        log.debug("Fetching previously saved grades for subject ID: {}", subjectId);
        Map<String, SubjectGrade> savedGrades = subjectGradeRepository.findAllBySubjectId(subjectId).stream()
                .collect(Collectors.toMap(g -> g.getStudent().getId(), Function.identity()));

        Map<String, CourseProgress> progress = progressService.calculate(subject, students.stream().map(User::getId).toList());
        List<GradebookRowDto> rows = new ArrayList<>();

        for (User student : students) {
            SubjectGrade savedGrade = savedGrades.get(student.getId());

            boolean signed = savedGrade != null && savedGrade.getIsSigned();
            Float manualScore = savedGrade != null ? savedGrade.getManualScore() : null;
            CourseProgress current = progress.get(student.getId());
            // Утверждённая оценка показывается такой, какой её подписали, даже если баллы потом изменились.
            float calculatedScore = signed ? savedGrade.getCalculatedScore() : current.score();
            float activeScore = manualScore != null ? manualScore : calculatedScore;

            rows.add(GradebookRowDto.builder()
                    .studentId(student.getId())
                    .studentName(student.getFullName())
                    .groupName(student.getGroup() != null ? student.getGroup().getGroupName() : "Без группы")
                    .calculatedScore(calculatedScore)
                    .manualScore(manualScore)
                    .finalGradeText(signed ? savedGrade.getFinalGradeText()
                            : GradeScale.toText(activeScore, subject.getAssessmentType()))
                    .passing(GradeScale.isPassing(activeScore, subject.getAssessmentType()))
                    .missingWorks(signed || manualScore != null ? List.of() : current.missingWorks())
                    .teacherComment(savedGrade != null ? savedGrade.getTeacherComment() : null)
                    .isSigned(signed)
                    .build());
        }

        log.debug("Gradebook generated successfully with {} rows for subject ID: {}", rows.size(), subjectId);
        return rows;
    }

    /**
     * Та же ведомость для приложения.
     *
     * @throws NoSuchElementException если предмета нет.
     */
    @Transactional(readOnly = true)
    public GradebookDto getGradebook(Long subjectId) {
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        return new GradebookDto(subjectId, subject.getTitle(), subject.getAssessmentType(),
                getGradebookRows(subjectId).stream()
                        .sorted(Comparator.comparing(GradebookRowDto::getGroupName)
                                .thenComparing(GradebookRowDto::getStudentName))
                        .map(row -> new GradebookEntryDto(row.getStudentId(), row.getStudentName(), row.getGroupName(),
                                row.getCalculatedScore(), row.getManualScore(), row.getTeacherComment(),
                                row.getFinalGradeText(), row.isPassing(), row.getMissingWorks(), row.getIsSigned()))
                        .toList());
    }

    /**
     * Сохраняет ручную корректировку баллов от преподавателя.
     * <p>
     * Позволяет преподавателю переопределить автоматически рассчитанный системой балл
     * студента. Обязывает указать текстовый комментарий с обоснованием изменения.
     * Блокирует любые изменения, если оценка уже была электронно подписана.
     *
     * @param dto          объект передачи данных с параметрами корректировки (балл, комментарий).
     * @param teacherEmail email преподавателя, вносящего изменения.
     * @throws NoSuchElementException если преподаватель, предмет или студент не найдены в БД.
     * @throws IllegalArgumentException если балл вне диапазона от 0 до 100.
     * @throws IllegalStateException если оценка уже утверждена или студент не записан на предмет.
     */
    @Transactional
    public void adjustGrade(AdjustGradeDto dto, String teacherEmail) {
        log.debug("Teacher [{}] is preparing to adjust grade for student ID: {} in subject ID: {}",
                teacherEmail, dto.getStudentId(), dto.getSubjectId());

        // Условие записано от обратного, чтобы не пропустить NaN.
        if (!(dto.getManualScore() >= 0 && dto.getManualScore() <= GradeScale.MAX_SCORE)) {
            throw new IllegalArgumentException("Итоговый балл должен быть от 0 до 100.");
        }

        User teacher = userRepository.findByEmail(teacherEmail).orElseThrow(() -> {
            log.warn("Teacher with email {} not found during grade adjustment", teacherEmail);
            return new NoSuchElementException("Преподаватель не найден.");
        });

        Subject subject = subjectRepository.findById(dto.getSubjectId()).orElseThrow(() -> {
            log.warn("Subject ID: {} not found during grade adjustment", dto.getSubjectId());
            return new NoSuchElementException("Предмет не найден.");
        });

        User student = userRepository.findById(dto.getStudentId()).orElseThrow(() -> {
            log.warn("Student ID: {} not found during grade adjustment", dto.getStudentId());
            return new NoSuchElementException("Студент не найден.");
        });
        checkEnrolled(student, subject);

        SubjectGrade grade = subjectGradeRepository
                .findBySubjectIdAndStudentId(dto.getSubjectId(), dto.getStudentId())
                .orElse(SubjectGrade.builder().subject(subject).student(student).build());

        if (grade.getIsSigned() != null && grade.getIsSigned()) {
            log.warn("Business logic violation: Attempt to adjust already signed grade for student ID: {} in subject ID: {}",
                    dto.getStudentId(), dto.getSubjectId());
            throw new IllegalStateException("Оценка уже утверждена и не может быть изменена.");
        }

        grade.setCalculatedScore(progressService.calculate(subject, dto.getStudentId()).score());
        grade.setManualScore(dto.getManualScore());
        grade.setTeacherComment(dto.getTeacherComment());
        grade.setFinalGradeText(GradeScale.toText(dto.getManualScore(), subject.getAssessmentType()));

        subjectGradeRepository.save(grade);
        log.info("Grade successfully adjusted manually to {} for student ID: {} in subject ID: {}",
                dto.getManualScore(), dto.getStudentId(), dto.getSubjectId());
    }

    /**
     * Утверждает (подписывает) итоговую оценку студента в ведомости.
     * <p>
     * Фиксирует текущий балл (автоматический или скорректированный вручную) как финальный.
     * Устанавливает дату подписания, после чего оценка становится доступной студенту и
     * недоступной для дальнейшего редактирования.
     * <p>
     * Автоматический балл пересчитывается в момент подписания. Подписать нельзя неудовлетворительную оценку, уже
     * подписанную и автоматическую без обязательных работ. Балл, выставленный вручную с обоснованием,
     * обязательных работ не требует: так преподаватель засчитывает курс по своему решению.
     *
     * @param subjectId    идентификатор учебного предмета.
     * @param studentId    уникальный строковый идентификатор студента (UUID).
     * @param teacherEmail email преподавателя, подписывающего оценку.
     * @throws NoSuchElementException если преподаватель, предмет или студент не найдены в БД.
     * @throws IllegalStateException если подписать оценку нельзя.
     */
    @Transactional
    public void signGrade(Long subjectId, String studentId, String teacherEmail) {
        log.debug("Teacher [{}] initiated grade signing for student ID: {} in subject ID: {}",
                teacherEmail, studentId, subjectId);

        User teacher = userRepository.findByEmail(teacherEmail).orElseThrow(() -> {
            log.warn("Teacher with email {} not found during grade signing", teacherEmail);
            return new NoSuchElementException("Преподаватель не найден.");
        });

        Subject subject = subjectRepository.findById(subjectId).orElseThrow(() -> {
            log.warn("Subject ID: {} not found during grade signing", subjectId);
            return new NoSuchElementException("Предмет не найден.");
        });

        User student = userRepository.findById(studentId).orElseThrow(() -> {
            log.warn("Student ID: {} not found during grade signing", studentId);
            return new NoSuchElementException("Студент не найден.");
        });
        checkEnrolled(student, subject);

        SubjectGrade grade = subjectGradeRepository
                .findBySubjectIdAndStudentId(subjectId, studentId)
                .orElse(SubjectGrade.builder()
                        .subject(subject)
                        .student(student)
                        .build());

        if (grade.getIsSigned()) {
            log.warn("Blocked repeated signing for student ID: {} in subject ID: {}", studentId, subjectId);
            throw new IllegalStateException("Оценка уже утверждена.");
        }

        CourseProgress progress = progressService.calculate(subject, studentId);
        if (grade.getManualScore() == null && !progress.missingWorks().isEmpty()) {
            log.warn("Blocked signing without mandatory works for student ID: {} in subject ID: {}", studentId, subjectId);
            throw new IllegalStateException("Невозможно утвердить оценку: не выполнены обязательные работы ("
                    + String.join(", ", progress.missingWorks()) + ").");
        }

        float activeScore = grade.getManualScore() != null ? grade.getManualScore() : progress.score();
        if (!GradeScale.isPassing(activeScore, subject.getAssessmentType())) {
            log.warn("Blocked attempt to sign a failing grade (score: {}) for student ID: {} in subject ID: {}",
                    activeScore, studentId, subjectId);
            throw new IllegalStateException(
                    "Невозможно утвердить неудовлетворительную оценку. Студент должен быть отправлен на пересдачу.");
        }

        grade.setCalculatedScore(progress.score());
        grade.setFinalGradeText(GradeScale.toText(activeScore, subject.getAssessmentType()));
        grade.setIsSigned(true);
        grade.setSignedAt(LocalDateTime.now());
        grade.setSignedByTeacher(teacher);

        subjectGradeRepository.save(grade);
        log.info("Grade successfully signed for student ID: {} in subject ID: {} by teacher [{}]",
                studentId, subjectId, teacherEmail);
    }

    /**
     * Возвращает успеваемость студента для страницы курса: утверждённую оценку или накопленный на сегодня балл.
     */
    @Transactional(readOnly = true)
    public StudentGradeDto getStudentGrade(Long subjectId, String email) {
        User student = userRepository.findByEmail(email).orElseThrow();
        SubjectGrade saved = subjectGradeRepository.findBySubjectIdAndStudentId(subjectId, student.getId()).orElse(null);
        if (saved != null && saved.getIsSigned()) {
            float score = saved.getManualScore() != null ? saved.getManualScore() : saved.getCalculatedScore();
            return new StudentGradeDto(score, List.of(), saved.getFinalGradeText());
        }

        CourseProgress progress = progressService.calculate(subjectRepository.findById(subjectId).orElseThrow(), student.getId());
        return new StudentGradeDto(progress.score(), progress.missingWorks(), null);
    }

    private void checkEnrolled(User student, Subject subject) {
        if (!groupRepository.existsByStudentsContainingAndSubjectsContaining(student, subject)) {
            log.warn("Student ID: {} is not enrolled in subject ID: {}", student.getId(), subject.getId());
            throw new IllegalStateException("Студент не записан на этот предмет.");
        }
    }
}
