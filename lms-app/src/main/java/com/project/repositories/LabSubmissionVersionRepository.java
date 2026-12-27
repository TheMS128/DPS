package com.project.repositories;

import com.project.models.LabSubmissionVersion;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Доступ к версиям решений лабораторных работ.
 */
public interface LabSubmissionVersionRepository extends JpaRepository<LabSubmissionVersion, Long> {
}
