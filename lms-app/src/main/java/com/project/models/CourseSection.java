package com.project.models;

import com.project.models.enums.ContentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.ArrayList;
import java.util.List;

/**
 * Раздел курса. Скрытый раздел студентам не виден вместе со всем содержимым.
 */
@Getter
@Setter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "course_sections")
public class CourseSection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Предмет. При его удалении разделы удаляет сама БД.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Subject subject;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ContentStatus status = ContentStatus.PUBLISHED;

    /**
     * Место среди разделов предмета.
     */
    @Column(nullable = false)
    private int position;

    /**
     * Элементы по порядку. Только для чтения: элемент переносится через {@link CourseItem#setSection}.
     */
    @OneToMany(mappedBy = "section")
    @OrderBy("position, id")
    @Builder.Default
    private List<CourseItem> items = new ArrayList<>();
}
