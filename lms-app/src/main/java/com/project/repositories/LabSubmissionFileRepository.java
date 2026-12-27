package com.project.repositories;

import com.project.models.LabSubmissionFile;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Доступ к файлам решений лабораторных работ.
 */
public interface LabSubmissionFileRepository extends JpaRepository<LabSubmissionFile, Long> {
}
