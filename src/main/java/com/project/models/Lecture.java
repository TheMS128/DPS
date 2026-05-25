package com.project.models;

import com.project.models.enums.ContentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Сущность лекционного занятия.
 * <p>
 * Группирует набор теоретических материалов (файлов)
 * и управляет их видимостью для обучающихся.
 *
 * @author Anonymous
 * @version 1.0
 */
@Getter
@Setter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "lectures")
public class Lecture {

    /**
     * Уникальный идентификатор лекции.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Название лекции или темы.
     */
    @Column(nullable = false)
    private String title;

    /**
     * Дата и время добавления материала в систему.
     */
    private LocalDateTime dateAdded;

    /**
     * Статус публикации (скрыто/опубликовано).
     */
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private ContentStatus status = ContentStatus.HIDDEN;

    /**
     * Предмет, в рамках которого читается лекция.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    /**
     * Список файлов, прикрепленных к данной лекции.
     */
    @OneToMany(mappedBy = "lecture", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<LectureAttachment> attachments = new ArrayList<>();
}
