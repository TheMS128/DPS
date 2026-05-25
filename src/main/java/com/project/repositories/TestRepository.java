package com.project.repositories;

import com.project.models.Test;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Компонент слоя доступа к данным для сущности Test.
 * <p>
 * Обеспечивает CRUD операции для структуры тестов и сохранение их ограничений.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface TestRepository extends JpaRepository<Test, Long> {
}
