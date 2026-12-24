package com.project.repositories;

import com.project.models.Question;
import com.project.repositories.projections.TestQuestionCountView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Компонент слоя доступа к данным для сущности Question.
 * <p>
 * Реализует выборку вопросов и вариантов ответов для формирования тестов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface QuestionRepository extends JpaRepository<Question, Long> {

    /**
     * Находит все вопросы, принадлежащие указанному тесту.
     * <p>
     *
     * @param testId идентификатор теста.
     * @return список вопросов.
     */
    List<Question> findByTestId(Long testId);

    /**
     * Находит вопросы теста в порядке создания.
     *
     * @param testId идентификатор теста.
     */
    List<Question> findByTestIdOrderByIdAsc(Long testId);

    /**
     * Подсчитывает количество вопросов в каждом тесте, относящемся к предмету.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @return список проекций, содержащих ID теста и количество вопросов в нем.
     */
    @Query("""
            SELECT q.test.id AS testId, COUNT(q.id) AS questionCount
            FROM Question q
            WHERE q.test.subject.id = :subjectId
            GROUP BY q.test.id
            """)
    List<TestQuestionCountView> countBySubjectId(@Param("subjectId") Long subjectId);
}
