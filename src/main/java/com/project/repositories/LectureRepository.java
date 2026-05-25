package com.project.repositories;

import com.project.models.Lecture;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Компонент слоя доступа к данным для сущности Lecture.
 * <p>
 * Обеспечивает хранение и извлечение метаданных лекционных материалов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface LectureRepository extends JpaRepository<Lecture, Long> {
}
