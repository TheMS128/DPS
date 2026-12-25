package com.project.services.gradebook;

import com.project.dto.subjects.AdjustGradeDto;
import com.project.dto.subjects.GradebookRowDto;
import com.project.models.LabSubmission;
import com.project.models.Subject;
import com.project.models.SubjectGrade;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.repositories.GroupRepository;
import com.project.repositories.LabSubmissionRepository;
import com.project.repositories.SubjectGradeRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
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

    private static final float MAX_FINAL_SCORE = 100;

    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final SubjectGradeRepository subjectGradeRepository;
    private final LabSubmissionRepository labSubmissionRepository;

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

        List<GradebookRowDto> rows = new ArrayList<>();

        for (User student : students) {
            SubjectGrade savedGrade = savedGrades.get(student.getId());

            float calculatedScore = calculateRawScore(subjectId, student.getId());
            float activeScore = savedGrade != null && savedGrade.getManualScore() != null
                    ? savedGrade.getManualScore() : calculatedScore;

            String finalGradeText = mapScoreToGrade(activeScore, subject.getAssessmentType().name());

            rows.add(GradebookRowDto.builder()
                    .studentId(student.getId())
                    .studentName(student.getFullName())
                    .groupName(student.getGroup() != null ? student.getGroup().getGroupName() : "Без группы")
                    .calculatedScore(calculatedScore)
                    .manualScore(savedGrade != null ? savedGrade.getManualScore() : null)
                    .finalGradeText(finalGradeText)
                    .teacherComment(savedGrade != null ? savedGrade.getTeacherComment() : null)
                    .isSigned(savedGrade != null && savedGrade.getIsSigned())
                    .build());
        }

        log.debug("Gradebook generated successfully with {} rows for subject ID: {}", rows.size(), subjectId);
        return rows;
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
        if (!(dto.getManualScore() >= 0 && dto.getManualScore() <= MAX_FINAL_SCORE)) {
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

        grade.setCalculatedScore(calculateRawScore(dto.getSubjectId(), dto.getStudentId()));
        grade.setManualScore(dto.getManualScore());
        grade.setTeacherComment(dto.getTeacherComment());
        grade.setFinalGradeText(mapScoreToGrade(dto.getManualScore(), subject.getAssessmentType().name()));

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
     * Блокирует подписание, если итоговая оценка является неудовлетворительной.
     *
     * @param subjectId    идентификатор учебного предмета.
     * @param studentId    уникальный строковый идентификатор студента (UUID).
     * @param teacherEmail email преподавателя, подписывающего оценку.
     * @throws NoSuchElementException если преподаватель, предмет или студент не найдены в БД.
     * @throws IllegalStateException если оценка ниже порогового значения (неудовлетворительно).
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

        if (grade.getCalculatedScore() == null) {
            grade.setCalculatedScore(calculateRawScore(subjectId, studentId));
        }

        float activeScore = grade.getManualScore() != null ? grade.getManualScore() : grade.getCalculatedScore();

        boolean isCredit = "CREDIT".equalsIgnoreCase(subject.getAssessmentType().name());
        boolean isFailingGrade = isCredit ? activeScore < 60 : activeScore <= 60;

        if (isFailingGrade) {
            log.warn("Blocked attempt to sign a failing grade (score: {}) for student ID: {} in subject ID: {}",
                    activeScore, studentId, subjectId);
            throw new IllegalStateException(
                    "Невозможно утвердить неудовлетворительную оценку. Студент должен быть отправлен на пересдачу.");
        }

        if (grade.getManualScore() == null) {
            grade.setFinalGradeText(mapScoreToGrade(grade.getCalculatedScore(), subject.getAssessmentType().name()));
        }

        grade.setIsSigned(true);
        grade.setSignedAt(LocalDateTime.now());
        grade.setSignedByTeacher(teacher);

        subjectGradeRepository.save(grade);
        log.info("Grade successfully signed for student ID: {} in subject ID: {} by teacher [{}]",
                studentId, subjectId, teacherEmail);
    }

    private void checkEnrolled(User student, Subject subject) {
        if (!groupRepository.existsByStudentsContainingAndSubjectsContaining(student, subject)) {
            log.warn("Student ID: {} is not enrolled in subject ID: {}", student.getId(), subject.getId());
            throw new IllegalStateException("Студент не записан на этот предмет.");
        }
    }

    /**
     * Рассчитывает сырой автоматический балл студента на основе сданных работ.
     * <p>
     * Складывает баллы только за проверенные преподавателем лабораторные работы,
     * а также добавляет максимальный балл среди завершенных попыток каждого теста.
     *
     * @param subjectId идентификатор предмета.
     * @param studentId идентификатор студента.
     * @return сумма баллов за лабораторные работы и тесты.
     */
    private float calculateRawScore(Long subjectId, String studentId) {
        float score = 0f;

        List<LabSubmission> submissions = labSubmissionRepository
                .findAllByStudentIdAndLabWorkSubjectId(studentId, subjectId);
        for (LabSubmission sub : submissions) {
            if (sub.getScore() != null) {
                score += sub.getScore();
            }
        }

        User student = userRepository.findById(studentId).orElse(null);
        if (student != null && student.getTestAttempts() != null) {
            Map<Long, Float> maxTestScores = new java.util.HashMap<>();
            for (TestAttempt ta : student.getTestAttempts()) {
                if (ta.getTest().getSubject().getId().equals(subjectId) && Boolean.TRUE.equals(ta.getIsCompleted())
                        && ta.getScore() != null) {
                    maxTestScores.merge(ta.getTest().getId(), ta.getScore(), Math::max);
                }
            }
            for (Float testScore : maxTestScores.values()) {
                score += testScore;
            }
        }

        return score;
    }

    /**
     * Преобразует числовой балл в текстовое представление оценки согласно форме контроля.
     *
     * @param score          накопленный балл (0-100).
     * @param assessmentType тип итоговой аттестации (CREDIT, DIFF_CREDIT, EXAM).
     * @return строковое представление оценки.
     */
    private String mapScoreToGrade(float score, String assessmentType) {
        if ("CREDIT".equalsIgnoreCase(assessmentType)) {
            return score >= 60 ? "Зачтено" : "Не зачтено";
        } else {
            if (score <= 60) {
                return "2 (Неудовл.)";
            }
            if (score <= 72) {
                return "3 (Удовл.)";
            }
            if (score <= 90) {
                return "4 (Хорошо)";
            }
            return "5 (Отлично)";
        }
    }
}
