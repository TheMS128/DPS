package com.project.services.gradebook;

import com.project.dto.api.ApiTime;
import com.project.dto.api.StudentStatisticsDto;
import com.project.dto.api.StudentStatisticsDto.CompletionDto;
import com.project.dto.api.StudentStatisticsDto.ScoreDto;
import com.project.dto.api.StudentStatisticsDto.TestScoresDto;
import com.project.dto.subjects.CourseItemDto;
import com.project.models.LabWork;
import com.project.models.Question;
import com.project.models.Subject;
import com.project.models.Test;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.repositories.LabSubmissionRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.TestAttemptRepository;
import com.project.repositories.UserRepository;
import com.project.services.coursecontent.ContentVisibilityService;
import com.project.services.coursecontent.CourseSectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Статистика студента по предмету. Баллы считает {@link CourseProgressService}, как и для ведомости.
 */
@Service
@RequiredArgsConstructor
public class StudentStatisticsService {

    private static final int PERCENT = 100;

    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final LabSubmissionRepository submissionRepository;
    private final TestAttemptRepository attemptRepository;
    private final ContentVisibilityService visibilityService;
    private final CourseSectionService sectionService;
    private final CourseProgressService progressService;

    /**
     * @throws SecurityException      если предмет студенту недоступен.
     * @throws NoSuchElementException если предмета нет.
     */
    @Transactional(readOnly = true)
    public StudentStatisticsDto getStatistics(Long subjectId, String email) {
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        User student = userRepository.findByEmail(email).orElseThrow();
        if (!visibilityService.canViewSubject(student, subject)) {
            throw new SecurityException("Доступ к предмету запрещен");
        }

        List<CourseItemDto> items = sectionService.getSections(subject, true).stream()
                .flatMap(section -> section.items().stream())
                .toList();
        List<LabWork> labs = items.stream().map(CourseItemDto::lab).filter(Objects::nonNull).toList();
        List<Test> tests = items.stream().map(CourseItemDto::test).filter(Objects::nonNull).toList();
        Set<Long> submitted = submissionRepository.findAllByStudentIdAndLabWorkSubjectId(student.getId(), subjectId).stream()
                .map(submission -> submission.getLabWork().getId())
                .collect(Collectors.toSet());
        Map<Long, List<TestAttempt>> attempts = attemptRepository
                .findByTestSubjectIdAndStudentIdAndIsCompletedTrueOrderByEndTimeAscIdAsc(subjectId, student.getId()).stream()
                .collect(Collectors.groupingBy(attempt -> attempt.getTest().getId()));

        // Предмет виден студенту только через его группу, поэтому группа есть.
        Map<String, CourseProgress> group = progressService.calculate(subject,
                userRepository.findByGroupId(student.getGroup().getId()).stream().map(User::getId).toList());
        float score = group.get(student.getId()).score();
        float average = (float) group.values().stream().mapToDouble(CourseProgress::score).average().orElseThrow();
        float required = requiredScore(labs, tests);

        return new StudentStatisticsDto(subjectId, subject.getTitle(), score, required,
                required == 0 ? null : (int) Math.min(score * PERCENT / required, PERCENT), average,
                new CompletionDto((int) labs.stream().filter(lab -> submitted.contains(lab.getId())).count(), labs.size()),
                new CompletionDto((int) tests.stream().filter(test -> attempts.containsKey(test.getId())).count(), tests.size()),
                tests.stream()
                        .filter(test -> attempts.containsKey(test.getId()))
                        .map(test -> toDto(test, attempts.get(test.getId())))
                        .toList());
    }

    /**
     * Сумма ограничена так же, как итоговый балл, иначе 100 % прогресса были бы недостижимы.
     */
    private static float requiredScore(List<LabWork> labs, List<Test> tests) {
        int sum = labs.stream().filter(LabWork::getIsMandatory).mapToInt(LabWork::getMaxScore).sum()
                + tests.stream().filter(Test::getIsMandatory).mapToInt(StudentStatisticsService::maxScore).sum();
        return Math.min(sum, GradeScale.MAX_SCORE);
    }

    private static int maxScore(Test test) {
        return test.getQuestions().stream().mapToInt(Question::getPoints).sum();
    }

    private static TestScoresDto toDto(Test test, List<TestAttempt> attempts) {
        return new TestScoresDto(test.getId(), test.getTitle(), maxScore(test), attempts.stream()
                .map(attempt -> new ScoreDto(ApiTime.toInstant(attempt.getEndTime()), attempt.getScore()))
                .toList());
    }
}
