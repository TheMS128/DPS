package com.project.repositories;

import com.project.models.SubjectGrade;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Компонент слоя доступа к данным для сущности SubjectGrade.
 * <p>
 * Обеспечивает работу с итоговыми оценками (электронной ведомостью).
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface SubjectGradeRepository extends JpaRepository<SubjectGrade, Long> {

    /**
     * Ищет итоговую оценку конкретного студента по конкретному предмету.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @param studentId уникальный идентификатор (UUID) студента.
     * @return Optional с сущностью оценки, если она существует.
     */
    Optional<SubjectGrade> findBySubjectIdAndStudentId(Long subjectId, String studentId);

    /**
     * Вытягивает всю электронную ведомость по предмету.
     * <p>
     * EntityGraph предотвращает N+1 проблему, извлекая связанные данные
     * о студенте, его группе и преподавателе за один SQL запрос.
     *
     * @param subjectId идентификатор предмета.
     * @return список всех оценок, выставленных по предмету.
     */
    @EntityGraph(attributePaths = {"student", "student.group", "signedByTeacher"})
    List<SubjectGrade> findAllBySubjectId(Long subjectId);

    /**
     * Все утверждённые оценки, для сводных отчётов.
     */
    List<SubjectGrade> findAllByIsSignedTrue();
}
