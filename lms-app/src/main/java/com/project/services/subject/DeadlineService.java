package com.project.services.subject;

import com.project.dto.api.ApiTime;
import com.project.dto.api.DeadlineDto;
import com.project.dto.subjects.CourseItemDto;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.repositories.LabSubmissionRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.TestAttemptRepository;
import com.project.repositories.UserRepository;
import com.project.services.coursecontent.CourseSectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Ближайшие сроки студента по всем его предметам.
 */
@Service
@RequiredArgsConstructor
public class DeadlineService {

    private static final int DAYS_AHEAD = 14;
    private static final int MAX_TASKS = 10;

    private final UserRepository userRepository;
    private final SubjectRepository subjectRepository;
    private final LabSubmissionRepository submissionRepository;
    private final TestAttemptRepository attemptRepository;
    private final CourseSectionService sectionService;

    /**
     * Возвращает видимые студенту тесты без завершённой попытки и лабораторные без решения, начиная с ближайшего срока.
     * Прошедшие сроки не показываются.
     */
    @Transactional(readOnly = true)
    public List<DeadlineDto> getDeadlines(String email) {
        User student = userRepository.findByEmail(email).orElseThrow();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime end = now.plusDays(DAYS_AHEAD);
        return subjectRepository.findStudentSubjects(student.getGroup(), ContentStatus.PUBLISHED).stream()
                .flatMap(this::tasks)
                .filter(task -> !task.deadline().isBefore(now) && !task.deadline().isAfter(end))
                .sorted(Comparator.comparing(Task::deadline).thenComparing(Task::title))
                // Выполненные отсеиваются после сортировки: запрос нужен только для первых заданий.
                .filter(task -> !isDone(task, student))
                .limit(MAX_TASKS)
                .map(DeadlineService::toDto)
                .toList();
    }

    private Stream<Task> tasks(Subject subject) {
        return sectionService.getSections(subject, true).stream()
                .flatMap(section -> section.items().stream())
                .map(item -> toTask(subject, item))
                .filter(task -> task.deadline() != null);
    }

    private static Task toTask(Subject subject, CourseItemDto item) {
        return switch (item.type()) {
            case TEST -> new Task(subject, item, item.test().getDeadline());
            case LAB -> new Task(subject, item, item.lab().getDeadline());
            case LECTURE -> new Task(subject, item, null);
        };
    }

    private boolean isDone(Task task, User student) {
        return task.isTest()
                ? attemptRepository.countByTestIdAndStudentIdAndIsCompletedTrue(task.item().test().getId(), student.getId()) > 0
                : submissionRepository.findByLabWorkIdAndStudentId(task.item().lab().getId(), student.getId()).isPresent();
    }

    private static DeadlineDto toDto(Task task) {
        CourseItemDto item = task.item();
        return new DeadlineDto(
                task.isTest() ? DeadlineDto.Kind.TEST : DeadlineDto.Kind.LAB,
                task.isTest() ? item.test().getId() : item.lab().getId(),
                item.title(), task.subject().getId(), task.subject().getTitle(),
                task.isTest() ? item.test().getIsMandatory() : item.lab().getIsMandatory(),
                ApiTime.toInstant(task.deadline()));
    }

    private record Task(Subject subject, CourseItemDto item, LocalDateTime deadline) {

        String title() {
            return item.title();
        }

        boolean isTest() {
            return item.test() != null;
        }
    }
}
