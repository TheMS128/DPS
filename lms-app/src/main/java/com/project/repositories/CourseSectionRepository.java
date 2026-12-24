package com.project.repositories;

import com.project.models.CourseSection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Репозиторий разделов курса.
 */
public interface CourseSectionRepository extends JpaRepository<CourseSection, Long> {

    List<CourseSection> findBySubjectIdOrderByPositionAscIdAsc(Long subjectId);
}
