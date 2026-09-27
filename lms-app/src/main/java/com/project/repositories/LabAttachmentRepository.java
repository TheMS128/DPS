package com.project.repositories;

import com.project.models.LabAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Компонент слоя доступа к данным для сущности LabAttachment.
 * <p>
 * Управляет прикрепленными методическими материалами (файлами преподавателя)
 * к лабораторным работам.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface LabAttachmentRepository extends JpaRepository<LabAttachment, Long> {
}
