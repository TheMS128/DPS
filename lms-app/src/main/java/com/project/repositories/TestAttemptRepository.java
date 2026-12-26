package com.project.repositories;

import com.project.models.TestAttempt;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Компонент слоя доступа к данным для сущности TestAttempt.
 * <p>
 * Обеспечивает учет результатов тестирования, контроль лимитов
 * и хранение истории прохождений.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface TestAttemptRepository extends JpaRepository<TestAttempt, Long> {

    /**
     * Подсчитывает количество завершенных попыток сдачи конкретного теста студентом.
     * <p>
     *
     * @param testId    идентификатор теста.
     * @param studentId UUID студента.
     * @return количество попыток со статусом isCompleted = true.
     */
    int countByTestIdAndStudentIdAndIsCompletedTrue(Long testId, String studentId);

    /**
     * Ищет активную (незавершенную) попытку прохождения теста.
     * <p>
     *
     * @param testId    идентификатор теста.
     * @param studentId UUID студента.
     * @return сущность попытки или null, если активных сессий нет.
     */
    TestAttempt findFirstByTestIdAndStudentIdAndIsCompletedFalse(Long testId, String studentId);

    /**
     * Возвращает историю успешных попыток сдачи теста студентом.
     * <p>
     *
     * @param testId    идентификатор теста.
     * @param studentId UUID студента.
     * @return список попыток, отсортированный от новых к старым.
     */
    @EntityGraph(attributePaths = {"test", "student"})
    List<TestAttempt> findByTestIdAndStudentIdAndIsCompletedTrueOrderByEndTimeDesc(Long testId, String studentId);

    /**
     * Находит попытку по ID и UUID студента для обеспечения безопасности данных.
     * <p>
     *
     * @param id        идентификатор попытки.
     * @param studentId UUID студента.
     * @return Optional с сущностью попытки.
     */
    Optional<TestAttempt> findByIdAndStudentId(Long id, String studentId);

    /**
     * Находит незавершённые попытки тестов с лимитом времени.
     *
     * @return попытки с предзагруженными тестом и студентом.
     */
    @EntityGraph(attributePaths = {"test", "student"})
    List<TestAttempt> findByIsCompletedFalseAndTestTimeLimitMinutesGreaterThan(int minutes);

    /**
     * Извлекает все завершенные попытки теста для формирования статистики.
     * <p>
     *
     * @param testId идентификатор теста.
     * @return список попыток с предзагруженными данными студентов и их групп.
     */
    @EntityGraph(attributePaths = {"student", "student.group"})
    List<TestAttempt> findByTestIdAndIsCompletedTrue(Long testId);

    /**
     * Извлекает результаты теста, отсортированные по убыванию балла.
     * <p>
     *
     * @param testId идентификатор теста.
     * @return отсортированный список лучших/худших попыток.
     */
    @EntityGraph(attributePaths = {"student", "student.group"})
    List<TestAttempt> findByTestIdAndIsCompletedTrueOrderByScoreDesc(Long testId);
}
