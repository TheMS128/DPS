package com.project.models;

import jakarta.persistence.*;
import lombok.*;

/**
 * Сущность прикрепленного к лекции файла.
 * <p>
 * Обеспечивает поддержку многофайловых лекций, храня пути
 * и оригинальные названия загруженных документов.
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
@Table(name = "lecture_attachments")
public class LectureAttachment {

    /**
     * Уникальный идентификатор файла лекции.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Исходное название документа.
     */
    @Column(nullable = false)
    private String originalFileName;

    /**
     * Относительный путь к файлу в системном хранилище.
     */
    @Column(nullable = false)
    private String filePath;

    /**
     * Лекция, к которой привязан файл.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lecture_id", nullable = false)
    private Lecture lecture;
}
