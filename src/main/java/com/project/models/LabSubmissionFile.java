package com.project.models;

import jakarta.persistence.*;
import lombok.*;

/**
 * Сущность прикрепленного файла в рамках решения студента.
 * <p>
 * Хранит метаданные отчетов и исходных кодов, загруженных
 * обучающимися в систему для проверки.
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
@Table(name = "lab_submission_files")
public class LabSubmissionFile {

    /**
     * Уникальный идентификатор файла решения.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Внутренний путь к файлу в хранилище.
     */
    @Column(name = "file_path", nullable = false)
    private String filePath;

    /**
     * Исходное имя загруженного файла.
     */
    @Column(name = "original_file_name", nullable = false)
    private String originalFileName;

    /**
     * Решение студента, к которому относится файл.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submission_id", nullable = false)
    private LabSubmission submission;
}
