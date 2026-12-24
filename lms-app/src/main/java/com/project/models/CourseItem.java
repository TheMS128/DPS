package com.project.models;

import com.project.models.enums.CourseItemType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Место лекции, теста или лабораторной в разделе курса.
 * <p>
 * Хранит только вид и идентификатор: сам тест или лекция о разделах не знает.
 */
@Getter
@Setter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "course_items", uniqueConstraints = @UniqueConstraint(columnNames = {"item_type", "item_id"}))
public class CourseItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private CourseSection section;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false)
    private CourseItemType type;

    /**
     * Идентификатор лекции, теста или лабораторной.
     */
    @Column(name = "item_id", nullable = false)
    private Long itemId;

    /**
     * Место внутри раздела.
     */
    @Column(nullable = false)
    private int position;
}
