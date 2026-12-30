package com.project.repositories;

import com.project.models.CourseItem;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Репозиторий элементов разделов.
 */
public interface CourseItemRepository extends JpaRepository<CourseItem, Long> {

    List<CourseItem> findBySectionIdOrderByPositionAscIdAsc(Long sectionId);

    boolean existsBySectionId(Long sectionId);

    /**
     * Лежит ли элемент в разделе с указанным статусом.
     */
    boolean existsByTypeAndItemIdAndSectionStatus(CourseItemType type, Long itemId, ContentStatus sectionStatus);

    Optional<CourseItem> findByTypeAndItemId(CourseItemType type, Long itemId);

    void deleteByTypeAndItemId(CourseItemType type, Long itemId);
}
