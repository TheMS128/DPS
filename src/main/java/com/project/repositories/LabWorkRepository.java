package com.project.repositories;

import com.project.models.LabWork;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Компонент слоя доступа к данным для сущности LabWork.
 * <p>
 * Предоставляет стандартные CRUD-операции для управления заданиями
 * к практическим и лабораторным работам.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface LabWorkRepository extends JpaRepository<LabWork, Long> {
}
