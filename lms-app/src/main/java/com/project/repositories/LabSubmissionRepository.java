package com.project.repositories;

import com.project.models.LabSubmission;
import com.project.repositories.projections.ItemScore;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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
     * <p>
     * Используется для проверки факта сдачи и перезаписи файла (при пересдаче).
     *
     * @param labWorkId идентификатор лабораторной работы.
     * @param studentId уникальный идентификатор (UUID) студента.
     * @return объект решения, если он существует.
     */
    Optional<LabSubmission> findByLabWorkIdAndStudentId(Long labWorkId, String studentId);

    /**
     * Находит решение студента и блокирует его до конца транзакции, чтобы оценка не появилась во время замены файлов.
     *
     * @param labWorkId идентификатор лабораторной работы.
     * @param studentId идентификатор студента.
     * @return объект решения, если он существует.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from LabSubmission s where s.labWork.id = :labWorkId and s.student.id = :studentId")
    Optional<LabSubmission> findForUpdate(@Param("labWorkId") Long labWorkId, @Param("studentId") String studentId);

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
     * Возвращает оценки студентов за лабораторные предмета. Непроверенные решения не попадают.
     */
    @Query("""
            select new com.project.repositories.projections.ItemScore(s.student.id, s.labWork.id, max(s.score))
            from LabSubmission s
            where s.labWork.subject.id = :subjectId and s.student.id in :studentIds and s.score is not null
            group by s.student.id, s.labWork.id""")
    List<ItemScore> findScores(@Param("subjectId") Long subjectId, @Param("studentIds") Collection<String> studentIds);
}
