package com.project.services.subject;

import com.project.dto.subjects.LectureDownloadDto;
import com.project.dto.subjects.StudentGradeDto;
import com.project.dto.subjects.SubjectDetailsDto;
import com.project.models.*;
import com.project.models.enums.ContentStatus;
import com.project.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Сервис для управления предметами и лекциями.
 * <p>
 * Инкапсулирует бизнес-логику получения списков курсов, фильтрации контента
 * в зависимости от прав доступа и безопасной загрузки файлов лекций.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubjectViewService {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final LectureRepository lectureRepository;
    private final SubjectRepository subjectRepository;
    private final LabSubmissionRepository labSubmissionRepository;
    private final SubjectGradeRepository subjectGradeRepository;

    @Value("${upload.path:uploads}")
    private String uploadPath;

    /**
     * Возвращает список предметов, доступных пользователю в зависимости от его роли.
     * <p>
     *
     * @param email     email текущего пользователя.
     * @param isAdmin   флаг прав администратора (полный доступ).
     * @param isTeacher флаг прав преподавателя (доступ к привязанным предметам).
     * @return список доступных предметов.
     */
    @Transactional(readOnly = true)
    public List<Subject> getSubjectsForUser(String email, boolean isAdmin, boolean isTeacher) {
        log.info("Fetching subjects list for user [{}]. Flags - isAdmin: {}, isTeacher: {}", email, isAdmin, isTeacher);

        User user = userRepository.findByEmail(email).orElseThrow();

        if (isAdmin) {
            return subjectRepository.findAllByOrderByTitleAsc();
        } else if (isTeacher) {
            return subjectRepository.findByTeachersContainingOrderByTitleAsc(user);
        } else {
            return subjectRepository.findStudentSubjects(user.getGroup(), ContentStatus.PUBLISHED);
        }
    }

    /**
     * Формирует объект с деталями предмета и отфильтрованным контентом.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @param email     email текущего пользователя.
     * @param isStaff   флаг прав персонала (админ или учитель), позволяющий видеть скрытый контент.
     * @return DTO с деталями предмета (SubjectDetailsDto).
     * @throws SecurityException если доступ к предмету запрещен для студента.
     */
    @Transactional(readOnly = true)
    public SubjectDetailsDto getSubjectDetails(Long subjectId, String email, boolean isStaff) {
        log.info("User [{}] requested subject details for subject ID: {}. isStaff: {}", email, subjectId, isStaff);

        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        User user = userRepository.findByEmail(email).orElseThrow();

        if (!isStaff && !groupRepository.existsByStudentsContainingAndSubjectsContaining(user, subject)) {
            log.warn("Access denied: User [{}] does not have permission to view subject ID: {}", email, subjectId);
            throw new SecurityException("Доступ к предмету запрещен");
        }

        List<Lecture> lectures = isStaff ? subject.getLectures() : subject.getLectures().stream()
                .filter(l -> l.getStatus() == ContentStatus.PUBLISHED)
                .collect(Collectors.toList());

        List<Test> tests = isStaff ? subject.getTests() : subject.getTests().stream()
                .filter(t -> t.getStatus() == ContentStatus.PUBLISHED)
                .collect(Collectors.toList());

        log.info("Successfully prepared details for subject ID: {} (Lectures: {}, Tests: {})", subjectId, lectures.size(), tests.size());
        return new SubjectDetailsDto(subject, lectures, tests, !isStaff);
    }

    /**
     * Подготавливает ресурс файла лекции для скачивания с проверкой безопасности.
     *
     * @param lectureId идентификатор запрашиваемой лекции.
     * @param fileId    идентификатор конкретного файла (прикрепления).
     * @param email     email текущего пользователя.
     * @param isStaff   флаг прав персонала (админ или учитель).
     * @return DTO (LectureDownloadDto), содержащее объект Resource и оригинальное имя файла.
     * @throws SecurityException если доступ запрещен или обнаружена попытка обхода каталога.
     * @throws RuntimeException  если запрошенный файл отсутствует на диске или поврежден.
     * @throws Exception         в случае ошибки ввода-вывода или формирования пути (URL).
     */
    @Transactional(readOnly = true)
    public LectureDownloadDto getLectureResource(Long lectureId, Long fileId, String email, boolean isStaff) throws Exception {
        log.info("User [{}] initiated file download for lecture ID: {}, file ID: {}", email, lectureId, fileId);

        Lecture lecture = lectureRepository.findById(lectureId).orElseThrow();
        User user = userRepository.findByEmail(email).orElseThrow();

        if (!isStaff) {
            if (lecture.getStatus() != ContentStatus.PUBLISHED ||
                    !groupRepository.existsByStudentsContainingAndSubjectsContaining(user, lecture.getSubject())) {
                log.warn("Access denied: User [{}] attempted to download restricted or unpublished lecture ID: {}", email, lectureId);
                throw new SecurityException("Доступ к лекции запрещен");
            }
        }

        LectureAttachment attachment = lecture.getAttachments().stream()
                .filter(att -> att.getId().equals(fileId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Файл не найден в данной лекции"));

        Path basePath = Paths.get(uploadPath).toAbsolutePath().normalize();
        String safePathStr = attachment.getFilePath().startsWith("/") ? attachment.getFilePath().substring(1) : attachment.getFilePath();
        Path file = basePath.resolve(safePathStr).normalize();

        if (!file.startsWith(basePath)) {
            log.error("CRITICAL: Path Traversal attempt detected! User [{}] tried to access path: [{}]", email, safePathStr);
            throw new SecurityException("Недопустимый путь к файлу (Path Traversal attempt)");
        }

        Resource resource = new UrlResource(file.toUri());
        if (!resource.exists()) {
            log.error("File inconsistency: Attachment ID: {} exists in DB, but file is missing on disk at path: [{}]", fileId, file.toAbsolutePath());
            throw new RuntimeException("Файл не найден на диске");
        }

        log.info("Successfully prepared resource for attachment ID: {}. File name: '{}'", fileId, attachment.getOriginalFileName());
        return new LectureDownloadDto(resource, attachment.getOriginalFileName());
    }

    /**
     * Рассчитывает текущий прогресс студента (сумму баллов) и итоговую оценку за курс.
     * Итоговая оценка возвращается только при условии, что она утверждена преподавателем в ведомости.
     *
     * @param subjectId идентификатор предмета.
     * @param email     email текущего студента.
     * @return DTO с информацией об успеваемости.
     */
    @Transactional(readOnly = true)
    public StudentGradeDto calculateStudentGrade(Long subjectId, String email) {
        log.info("Calculating grade for student [{}] in subject ID: {}", email, subjectId);

        User student = userRepository.findByEmail(email).orElseThrow();
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();

        SubjectGrade savedGrade = subjectGradeRepository.findBySubjectIdAndStudentId(subjectId, student.getId()).orElse(null);

        if (savedGrade != null && Boolean.TRUE.equals(savedGrade.getIsSigned())) {
            float finalScore = savedGrade.getManualScore() != null ? savedGrade.getManualScore() : savedGrade.getCalculatedScore();
            log.info("Returning signed final grade for student [{}]. Final Score: {}", email, finalScore);
            return new StudentGradeDto(finalScore, true, savedGrade.getFinalGradeText());
        }

        float currentScore = 0f;

        List<LabSubmission> submissions = labSubmissionRepository.findAllByStudentIdAndLabWorkSubjectId(student.getId(), subjectId);
        List<Long> gradedLabWorkIds = new ArrayList<>();

        for (LabSubmission sub : submissions) {
            if (sub.getScore() != null) {
                gradedLabWorkIds.add(sub.getLabWork().getId());
                currentScore += sub.getScore();
            }
        }

        if (student.getTestAttempts() != null) {
            Map<Long, Float> maxTestScores = new HashMap<>();
            for (TestAttempt ta : student.getTestAttempts()) {
                if (ta.getTest().getSubject().getId().equals(subjectId) && Boolean.TRUE.equals(ta.getIsCompleted()) && ta.getScore() != null) {
                    maxTestScores.merge(ta.getTest().getId(), ta.getScore(), Math::max);
                }
            }
            for (Float testScore : maxTestScores.values()) {
                currentScore += testScore;
            }
        }

        boolean allMandatoryLabsGraded = subject.getLabWorks().stream()
                .filter(LabWork::getIsMandatory)
                .allMatch(lab -> gradedLabWorkIds.contains(lab.getId()));

        log.info("Student [{}] current score: {}. All mandatory labs graded: {}", email, currentScore, allMandatoryLabsGraded);

        return new StudentGradeDto(currentScore, allMandatoryLabsGraded, null);
    }
}
