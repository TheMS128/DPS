package com.project.services.gradebook;

import com.project.dto.api.SubjectStatisticsDto;
import com.project.dto.api.SubjectStatisticsDto.ScoreRangeDto;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.CourseItemType;
import com.project.repositories.GroupRepository;
import com.project.repositories.LabSubmissionRepository;
import com.project.repositories.SubjectRepository;
import com.project.services.coursecontent.ContentVisibilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Статистика предмета для преподавателя. Права проверяет контроллер.
 * <p>
 * Берётся сумма баллов из {@link CourseProgressService}: ручная корректировка в ведомости её не меняет.
 */
@Service
@RequiredArgsConstructor
public class SubjectStatisticsService {

    private static final int PERCENT = 100;

    private final SubjectRepository subjectRepository;
    private final GroupRepository groupRepository;
    private final LabSubmissionRepository submissionRepository;
    private final ContentVisibilityService visibilityService;
    private final CourseProgressService progressService;

    /**
     * @throws NoSuchElementException если предмета нет.
     */
    @Transactional(readOnly = true)
    public SubjectStatisticsDto getStatistics(Long subjectId) {
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        List<String> students = groupRepository.findAllBySubjectsContaining(subject).stream()
                .flatMap(group -> group.getStudents().stream())
                .map(User::getId)
                .distinct()
                .toList();
        List<Long> labs = subject.getLabWorks().stream()
                .filter(lab -> visibilityService.isPublished(CourseItemType.LAB, lab.getId(), lab.getStatus()))
                .map(LabWork::getId)
                .toList();
        List<Float> scores = progressService.calculate(subject, students).values().stream().map(CourseProgress::score).toList();
        int failing = (int) scores.stream()
                .filter(score -> !GradeScale.isPassing(score, subject.getAssessmentType()))
                .count();

        return new SubjectStatisticsDto(subjectId, subject.getTitle(), students.size(), ranges(scores),
                (int) submissionRepository.countUnchecked(labs, students), failing,
                students.isEmpty() ? null : Math.round((float) failing * PERCENT / students.size()));
    }

    private static List<ScoreRangeDto> ranges(Collection<Float> scores) {
        List<ScoreRangeDto> ranges = new ArrayList<>();
        int from = 0;
        for (int to : GradeScale.RANGE_ENDS) {
            // Нижняя граница первого интервала включается, у остальных она принадлежит предыдущему.
            int previous = from - 1;
            ranges.add(new ScoreRangeDto(from, to,
                    (int) scores.stream().filter(score -> score > previous && score <= to).count()));
            from = to + 1;
        }
        return ranges;
    }
}
