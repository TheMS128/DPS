package com.project.services.subject;

import com.project.dto.api.SubjectCardDto;
import com.project.dto.subjects.CourseItemDto;
import com.project.dto.subjects.FileDownloadDto;
import com.project.dto.subjects.StudentGradeDto;
import com.project.dto.subjects.SubjectDetailsDto;
import com.project.models.LabAttachment;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Lecture;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.SubjectGrade;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.repositories.LabSubmissionRepository;
import com.project.repositories.LabWorkRepository;
import com.project.repositories.LectureRepository;
import com.project.repositories.SubjectGradeRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import com.project.services.coursecontent.ContentVisibilityService;
import com.project.services.coursecontent.CourseSectionService;
import com.project.storage.FileStorage;
import com.project.storage.StoredFileNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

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
    private final LectureRepository lectureRepository;
    private final SubjectRepository subjectRepository;
    private final LabSubmissionRepository labSubmissionRepository;
    private final SubjectGradeRepository subjectGradeRepository;
    private final LabWorkRepository labWorkRepository;
    private final FileStorage fileStorage;
    private final CourseSectionService sectionService;
    private final ContentVisibilityService visibilityService;

    /**
     * Возвращает карточки предметов: администратору — всех, преподавателю — своих,
     * остальным — опубликованных предметов своей группы.
     *
     * @param email email текущего пользователя.
     */
    @Transactional(readOnly = true)
    public List<SubjectCardDto> getSubjectCards(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return switch (user.getRole()) {
            case ROLE_ADMIN -> toStaffCards(subjectRepository.findAllByOrderByTitleAsc());
            case ROLE_TEACHER -> toStaffCards(subjectRepository.findByTeachersContainingOrderByTitleAsc(user));
            default -> subjectRepository.findStudentSubjects(user.getGroup(), ContentStatus.PUBLISHED).stream()
                    .map(this::toStudentCard)
                    .toList();
        };
    }

    private static List<SubjectCardDto> toStaffCards(List<Subject> subjects) {
        return subjects.stream()
                .map(subject -> toCard(subject, subject.getLectures().size(), subject.getTests().size(),
                        subject.getEnrolledGroups().size()))
                .toList();
    }

    /**
     * Считает только видимое студенту: иначе число выдало бы, что в курсе есть скрытые материалы.
     */
    private SubjectCardDto toStudentCard(Subject subject) {
        List<CourseItemType> visible = sectionService.getSections(subject, true).stream()
                .flatMap(section -> section.items().stream())
                .map(CourseItemDto::type)
                .toList();
        return toCard(subject, Collections.frequency(visible, CourseItemType.LECTURE),
                Collections.frequency(visible, CourseItemType.TEST), null);
    }

    private static SubjectCardDto toCard(Subject subject, int lectureCount, int testCount, Integer groupCount) {
        return new SubjectCardDto(subject.getId(), subject.getTitle(), subject.getDescription(),
                subject.getStatus() == ContentStatus.PUBLISHED, subject.getSubjectType(), subject.getAssessmentType(),
                lectureCount, testCount, groupCount);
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

        if (!visibilityService.canViewSubject(user, subject)) {
            log.warn("Access denied: User [{}] does not have permission to view subject ID: {}", email, subjectId);
            throw new SecurityException("Доступ к предмету запрещен");
        }

        return new SubjectDetailsDto(subject, sectionService.getSections(subject, !isStaff), !isStaff);
    }

    /**
     * Подготавливает файл лекции к скачиванию с проверкой прав.
     *
     * @param lectureId идентификатор запрашиваемой лекции.
     * @param fileId    идентификатор конкретного файла (прикрепления).
     * @param email     email текущего пользователя.
     * @return файл и его оригинальное имя.
     * @throws SecurityException           если студенту лекция недоступна.
     * @throws NoSuchElementException      если лекции или файла в ней нет.
     * @throws StoredFileNotFoundException если запись в БД есть, а файла в хранилище нет.
     */
    @Transactional(readOnly = true)
    public FileDownloadDto getLectureResource(Long lectureId, Long fileId, String email) {
        log.info("User [{}] initiated file download for lecture ID: {}, file ID: {}", email, lectureId, fileId);

        Lecture lecture = lectureRepository.findById(lectureId).orElseThrow();
        User user = userRepository.findByEmail(email).orElseThrow();

        if (!visibilityService.canViewItem(
                user, lecture.getSubject(), CourseItemType.LECTURE, lectureId, lecture.getStatus())) {
            log.warn("Access denied: User [{}] attempted to download restricted or unpublished lecture ID: {}", email, lectureId);
            throw new SecurityException("Доступ к лекции запрещен");
        }

        LectureAttachment attachment = lecture.getAttachments().stream()
                .filter(att -> att.getId().equals(fileId))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("Файл не найден в данной лекции"));

        return new FileDownloadDto(fileStorage.load(attachment.getFilePath()), attachment.getOriginalFileName());
    }

    /**
     * Возвращает лабораторную работу для её страницы.
     *
     * @param labId идентификатор лабораторной работы.
     * @param email email текущего пользователя.
     * @throws SecurityException      если студенту работа недоступна.
     * @throws NoSuchElementException если лабораторной нет.
     */
    @Transactional(readOnly = true)
    public LabWork getLab(Long labId, String email) {
        LabWork lab = labWorkRepository.findById(labId).orElseThrow();
        User user = userRepository.findByEmail(email).orElseThrow();
        if (!visibilityService.canViewItem(user, lab.getSubject(), CourseItemType.LAB, labId, lab.getStatus())) {
            log.warn("Access denied: User [{}] is not permitted to access lab ID: {}", email, labId);
            throw new SecurityException("Доступ к лабораторной работе запрещен");
        }
        return lab;
    }

    /**
     * Подготавливает методический материал лабораторной работы к скачиванию с проверкой прав.
     *
     * @param labId   идентификатор лабораторной работы.
     * @param fileId  идентификатор вложения.
     * @param email   email текущего пользователя.
     * @return файл и его оригинальное имя.
     * @throws SecurityException           если студенту работа недоступна.
     * @throws NoSuchElementException      если лабораторной или вложения в ней нет.
     * @throws StoredFileNotFoundException если запись в БД есть, а файла в хранилище нет.
     */
    @Transactional(readOnly = true)
    public FileDownloadDto getLabAttachmentResource(Long labId, Long fileId, String email) {
        LabWork lab = getLab(labId, email);

        LabAttachment attachment = lab.getAttachments().stream()
                .filter(att -> att.getId().equals(fileId))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("Файл не найден в данной лабораторной работе"));

        return new FileDownloadDto(fileStorage.load(attachment.getFilePath()), attachment.getOriginalFileName());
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
                if (ta.getTest().getSubject().getId().equals(subjectId) && Boolean.TRUE.equals(ta.getIsCompleted())
                        && ta.getScore() != null) {
                    maxTestScores.merge(ta.getTest().getId(), ta.getScore(), Math::max);
                }
            }
            for (Float testScore : maxTestScores.values()) {
                currentScore += testScore;
            }
        }

        boolean allMandatoryLabsGraded = subject.getLabWorks().stream()
                .filter(LabWork::getIsMandatory)
                // Работа, которую студент не видит, допуску не мешает.
                .filter(lab -> visibilityService.canViewItem(
                        student, subject, CourseItemType.LAB, lab.getId(), lab.getStatus()))
                .allMatch(lab -> gradedLabWorkIds.contains(lab.getId()));

        log.info("Student [{}] current score: {}. All mandatory labs graded: {}", email, currentScore, allMandatoryLabsGraded);

        return new StudentGradeDto(currentScore, allMandatoryLabsGraded, null);
    }
}
