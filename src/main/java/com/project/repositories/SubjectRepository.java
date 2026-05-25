package com.project.repositories;

import com.project.models.Group;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Компонент слоя доступа к данным для сущности Subject.
 * <p>
 * Обеспечивает доступ к метаданным курсов, управляет связями с преподавателями
 * и учебными группами, а также предоставляет методы для валидации контента.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface SubjectRepository extends JpaRepository<Subject, Long> {

    /**
     * Возвращает список всех предметов, отсортированный по названию.
     * <p>
     * Использует EntityGraph для загрузки коллекции преподавателей,
     * предотвращая проблему N+1 в панели администратора.
     *
     * @return список сущностей Subject.
     */
    @EntityGraph(attributePaths = {"teachers"})
    List<Subject> findAllByOrderByTitleAsc();

    /**
     * Находит предметы, закрепленные за конкретным преподавателем.
     * <p>
     *
     * @param teacher сущность пользователя с ролью TEACHER.
     * @return отсортированный по алфавиту список предметов.
     */
    @EntityGraph(attributePaths = {"teachers"})
    List<Subject> findByTeachersContainingOrderByTitleAsc(User teacher);

    /**
     * Проверяет наличие связи между предметом и преподавателем.
     * <p>
     * Используется для валидации прав доступа перед редактированием курса.
     *
     * @param id      идентификатор предмета.
     * @param teacher сущность преподавателя.
     * @return true, если преподаватель имеет доступ к управлению предметом.
     */
    boolean existsByIdAndTeachersContaining(Long id, User teacher);

    /**
     * Находит опубликованные предметы, доступные студентам конкретной группы.
     * <p>
     *
     * @param group  учебная группа.
     * @param status целевой статус публикации (обычно PUBLISHED).
     * @return список доступных предметов.
     */
    @EntityGraph(attributePaths = {"teachers"})
    @Query("SELECT s FROM Subject s WHERE :group MEMBER OF s.enrolledGroups AND s.status = :status ORDER BY s.title ASC")
    List<Subject> findStudentSubjects(@Param("group") Group group, @Param("status") ContentStatus status);

    /**
     * Выполняет поиск предметов по вхождению строки в название или описание.
     * <p>
     *
     * @param title       подстрока для поиска в названии.
     * @param description подстрока для поиска в описании.
     * @return список найденных предметов.
     */
    @EntityGraph(attributePaths = {"teachers"})
    List<Subject> findByTitleContainingIgnoreCaseOrDescriptionContainingIgnoreCase(String title, String description);

    /**
     * Проверяет наличие лекций в предмете.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @return true, если в предмете есть хотя бы одна лекция.
     */
    @Query("SELECT CASE WHEN COUNT(l) > 0 THEN true ELSE false END FROM Lecture l WHERE l.subject.id = :subjectId")
    boolean hasLectures(@Param("subjectId") Long subjectId);

    /**
     * Проверяет наличие тестов в предмете.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @return true, если в предмете создан хотя бы один тест.
     */
    @Query("SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END FROM Test t WHERE t.subject.id = :subjectId")
    boolean hasTests(@Param("subjectId") Long subjectId);

    /**
     * Проверяет наличие вопросов во всех тестах предмета.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @return true, если хотя бы один тест предмета содержит вопросы.
     */
    @Query("SELECT CASE WHEN COUNT(q) > 0 THEN true ELSE false END FROM Question q WHERE q.test.subject.id = :subjectId")
    boolean hasQuestions(@Param("subjectId") Long subjectId);
}
