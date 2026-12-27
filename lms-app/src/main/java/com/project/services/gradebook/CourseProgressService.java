package com.project.services.gradebook;

import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.Test;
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
import java.util.stream.Stream;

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
        Map<String, Map<Long, Float>> labScores = byStudent(submissionRepository.findScores(subject.getId(), studentIds));
        Map<String, Map<Long, Float>> testScores = byStudent(attemptRepository.findBestScores(subject.getId(), studentIds));
        // Работа, которую студенты не видят, утверждению не мешает. Скрытие самого предмета требований не отменяет.
        List<LabWork> requiredLabs = subject.getLabWorks().stream()
                .filter(LabWork::getIsMandatory)
                .filter(lab -> visibilityService.isPublished(CourseItemType.LAB, lab.getId(), lab.getStatus()))
                .sorted(Comparator.comparing(LabWork::getId))
                .toList();
        List<Test> requiredTests = subject.getTests().stream()
                .filter(Test::getIsMandatory)
                .filter(test -> visibilityService.isPublished(CourseItemType.TEST, test.getId(), test.getStatus()))
                .sorted(Comparator.comparing(Test::getId))
                .toList();

        return studentIds.stream().distinct().collect(Collectors.toMap(Function.identity(), studentId -> {
            Map<Long, Float> labs = labScores.getOrDefault(studentId, Map.of());
            Map<Long, Float> tests = testScores.getOrDefault(studentId, Map.of());
            List<String> missing = Stream.concat(
                    requiredLabs.stream().filter(lab -> !labs.containsKey(lab.getId())).map(LabWork::getTitle),
                    requiredTests.stream().filter(test -> !tests.containsKey(test.getId())).map(Test::getTitle)).toList();
            return new CourseProgress(Math.min(sum(labs) + sum(tests), GradeScale.MAX_SCORE), missing);
        }));
    }

    public CourseProgress calculate(Subject subject, String studentId) {
        return calculate(subject, List.of(studentId)).get(studentId);
    }

    private static float sum(Map<Long, Float> scores) {
        return (float) scores.values().stream().mapToDouble(Float::doubleValue).sum();
    }

    /**
     * Баллы по идентификатору работы для каждого студента.
     */
    private static Map<String, Map<Long, Float>> byStudent(List<ItemScore> scores) {
        return scores.stream().collect(Collectors.groupingBy(ItemScore::studentId,
                Collectors.toMap(ItemScore::itemId, ItemScore::score)));
    }
}
