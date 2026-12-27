package com.project.services.gradebook;

import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.enums.CourseItemType;
import com.project.repositories.LabSubmissionRepository;
import com.project.repositories.TestAttemptRepository;
import com.project.repositories.projections.ItemScore;
import com.project.services.coursecontent.ContentVisibilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Единственный расчёт итогового балла: им пользуются и ведомость, и страница студента.
 * <p>
 * Балл — сумма оценок за лабораторные и лучших завершённых попыток каждого теста.
 */
@Service
@RequiredArgsConstructor
public class CourseProgressService {

    private final LabSubmissionRepository submissionRepository;
    private final TestAttemptRepository attemptRepository;
    private final ContentVisibilityService visibilityService;

    /**
     * Считает успеваемость сразу для всех указанных студентов: число запросов к базе от их количества не зависит.
     *
     * @return успеваемость по идентификатору студента
     */
    @Transactional(readOnly = true)
    public Map<String, CourseProgress> calculate(Subject subject, Collection<String> studentIds) {
        Map<String, List<ItemScore>> labScores = byStudent(submissionRepository.findScores(subject.getId(), studentIds));
        Map<String, List<ItemScore>> testScores = byStudent(attemptRepository.findBestScores(subject.getId(), studentIds));
        // Работа, которую студенты не видят, допуску не мешает. Скрытие самого предмета требований не отменяет.
        List<LabWork> requiredLabs = subject.getLabWorks().stream()
                .filter(LabWork::getIsMandatory)
                .filter(lab -> visibilityService.isPublished(CourseItemType.LAB, lab.getId(), lab.getStatus()))
                .sorted(Comparator.comparing(LabWork::getId))
                .toList();

        return studentIds.stream().distinct().collect(Collectors.toMap(Function.identity(), studentId -> progress(
                labScores.getOrDefault(studentId, List.of()), testScores.getOrDefault(studentId, List.of()), requiredLabs)));
    }

    public CourseProgress calculate(Subject subject, String studentId) {
        return calculate(subject, List.of(studentId)).get(studentId);
    }

    private static CourseProgress progress(List<ItemScore> labs, List<ItemScore> tests, List<LabWork> requiredLabs) {
        return new CourseProgress(Math.min(sum(labs) + sum(tests), GradeScale.MAX_SCORE), requiredLabs.stream()
                .filter(lab -> labs.stream().noneMatch(score -> score.itemId().equals(lab.getId())))
                .map(LabWork::getTitle)
                .toList());
    }

    private static float sum(List<ItemScore> scores) {
        return (float) scores.stream().mapToDouble(ItemScore::score).sum();
    }

    private static Map<String, List<ItemScore>> byStudent(List<ItemScore> scores) {
        return scores.stream().collect(Collectors.groupingBy(ItemScore::studentId));
    }
}
