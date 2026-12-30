package com.project.repositories;

import com.project.models.LabSubmission;
import com.project.repositories.projections.ItemScore;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Компонент слоя доступа к данным для сущности LabSubmission.
 * <p>
 * Предоставляет методы для поиска ответов конкретных студентов и
 * массовой выгрузки решений для проверки лектором.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface LabSubmissionRepository extends JpaRepository<LabSubmission, Long> {

    /**
     * Выполняет поиск решения конкретного студента для определенной лабораторной работы.
     *
     * @param labWorkId идентификатор лабораторной работы.
     * @param studentId уникальный идентификатор (UUID) студента.
     * @return объект решения, если он существует.
     */
    Optional<LabSubmission> findByLabWorkIdAndStudentId(Long labWorkId, String studentId);

    /**
     * Находит решение, которое отправил пользователь с этим адресом.
     */
    Optional<LabSubmission> findByLabWorkIdAndStudentEmail(Long labWorkId, String email);

    /**
     * Извлекает все решения, загруженные студентами для указанной лабораторной работы.
     * <p>
     * Использование EntityGraph предотвращает проблему N+1, сразу подтягивая
     * связанные сущности студента и его группы.
     *
     * @param labWorkId идентификатор лабораторной работы.
     * @return список всех загруженных решений.
     */
    @EntityGraph(attributePaths = {"student", "student.group"})
    List<LabSubmission> findAllByLabWorkId(Long labWorkId);

    /**
     * Извлекает все решения конкретного студента в рамках одного предмета.
     * <p>
     *
     * @param studentId уникальный идентификатор (UUID) студента.
     * @param subjectId идентификатор предмета.
     * @return список найденных решений.
     */
    List<LabSubmission> findAllByStudentIdAndLabWorkSubjectId(String studentId, Long subjectId);

    /**
     * Возвращает действующие оценки студентов за лабораторные предмета: у последней проверенной версии каждого решения.
     */
    @Query("""
            select new com.project.repositories.projections.ItemScore(s.student.id, s.labWork.id, v.score)
            from LabSubmissionVersion v join v.submission s
            where s.labWork.subject.id = :subjectId and s.student.id in :studentIds and v.score is not null
              and not exists (select 1 from LabSubmissionVersion newer
                              where newer.submission = s and newer.score is not null and newer.number > v.number)""")
    List<ItemScore> findScores(@Param("subjectId") Long subjectId, @Param("studentIds") Collection<String> studentIds);

    /**
     * Считает решения указанных студентов, последняя версия которых ещё не проверена.
     */
    @Query("""
            select count(v) from LabSubmissionVersion v join v.submission s
            where s.labWork.id in :labIds and s.student.id in :studentIds and v.score is null
              and not exists (select 1 from LabSubmissionVersion newer
                              where newer.submission = s and newer.number > v.number)""")
    long countUnchecked(@Param("labIds") Collection<Long> labIds, @Param("studentIds") Collection<String> studentIds);
}
