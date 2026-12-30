package com.project.services.subject;

import com.project.dto.api.ApiTime;
import com.project.dto.api.CourseDto;
import com.project.dto.api.FileDto;
import com.project.dto.subjects.CourseItemDto;
import com.project.dto.subjects.CourseSectionDto;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Lecture;
import com.project.models.Subject;
import com.project.models.Test;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.LabSubmissionRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import com.project.services.coursecontent.ContentVisibilityService;
import com.project.services.coursecontent.CourseSectionService;
import com.project.services.gradebook.GradebookService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Собирает страницу курса для студента, преподавателя и администратора.
 */
@Service
@RequiredArgsConstructor
public class CourseViewService {

    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final LabSubmissionRepository submissionRepository;
    private final ContentVisibilityService visibilityService;
    private final CourseSectionService sectionService;
    private final GradebookService gradebookService;

    /**
     * Возвращает курс. Студенту приходят только видимые ему разделы и элементы, а ещё его решения и успеваемость.
     *
     * @throws SecurityException      если курс пользователю недоступен.
     * @throws NoSuchElementException если предмета нет.
     */
    @Transactional(readOnly = true)
    public CourseDto getCourse(Long subjectId, String email) {
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        User user = userRepository.findByEmail(email).orElseThrow();
        if (!visibilityService.canViewSubject(user, subject)) {
            throw new SecurityException("Доступ к предмету запрещен");
        }

        boolean student = user.getRole() == Role.ROLE_STUDENT;
        Map<Long, LabSubmission> submissions = student
                ? submissionRepository.findAllByStudentIdAndLabWorkSubjectId(user.getId(), subjectId).stream()
                        .collect(Collectors.toMap(submission -> submission.getLabWork().getId(), Function.identity()))
                : Map.of();
        return new CourseDto(subject.getId(), subject.getTitle(), subject.getDescription(), subject.getSubjectType(),
                subject.getAssessmentType(), student ? gradebookService.getStudentGrade(subjectId, email) : null,
                sectionService.getSections(subject, student).stream()
                        .map(section -> toDto(section, student, submissions))
                        .toList());
    }

    private static CourseDto.SectionDto toDto(CourseSectionDto section, boolean student, Map<Long, LabSubmission> submissions) {
        return new CourseDto.SectionDto(section.id(), section.title(), section.hidden(), section.items().stream()
                .map(item -> toDto(item, student, submissions))
                .toList());
    }

    private static CourseDto.ItemDto toDto(CourseItemDto item, boolean student, Map<Long, LabSubmission> submissions) {
        return new CourseDto.ItemDto(item.id(), item.title(), item.hidden(),
                item.lecture() == null ? null : toDto(item.lecture()),
                item.test() == null ? null : toDto(item.test()),
                item.lab() == null ? null : toDto(item.lab(), student, submissions.get(item.lab().getId())));
    }

    private static CourseDto.LectureDto toDto(Lecture lecture) {
        return new CourseDto.LectureDto(lecture.getId(), ApiTime.toInstant(lecture.getDateAdded()), lecture.getAttachments().stream()
                .map(file -> new FileDto(file.getId(), file.getOriginalFileName()))
                .toList());
    }

    private static CourseDto.TestDto toDto(Test test) {
        return new CourseDto.TestDto(test.getId(), test.getIsMandatory(), test.getTimeLimitMinutes(), test.getMaxAttempts(),
                ApiTime.toInstant(test.getDeadline()));
    }

    private static CourseDto.LabDto toDto(LabWork lab, boolean student, LabSubmission submission) {
        return new CourseDto.LabDto(lab.getId(), lab.getIsMandatory(), lab.getMaxScore(), ApiTime.toInstant(lab.getDeadline()),
                student ? toState(submission) : null, submission == null ? null : submission.getScore());
    }

    private static CourseDto.SubmissionState toState(LabSubmission submission) {
        if (submission == null) {
            return CourseDto.SubmissionState.NOT_SUBMITTED;
        }
        Float score = submission.getVersions().getLast().getScore();
        return score == null ? CourseDto.SubmissionState.ON_REVIEW : CourseDto.SubmissionState.GRADED;
    }
}
