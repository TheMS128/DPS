package com.project.repositories;

import com.project.models.StudentAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Компонент слоя доступа к данным для сущности StudentAnswer.
 * <p>
 * Предназначен для сохранения истории ответов студентов в рамках
 * попыток тестирования.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface StudentAnswerRepository extends JpaRepository<StudentAnswer, Long> {
}
