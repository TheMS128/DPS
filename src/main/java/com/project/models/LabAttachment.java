package com.project.models;

import jakarta.persistence.*;
import lombok.*;

/**
 * Сущность прикрепленного файла с заданием к лабораторной работе.
 * <p>
 * Хранит методические материалы, загруженные преподавателем
 * для выполнения практического задания.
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
@Table(name = "lab_attachments")
public class LabAttachment {

    /**
     * Уникальный идентификатор файла.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Путь к файлу на сервере.
     */
    @Column(name = "file_path", nullable = false)
    private String filePath;

    /**
     * Исходное имя файла при загрузке.
     */
    @Column(name = "original_file_name", nullable = false)
    private String originalFileName;

    /**
     * Лабораторная работа, к которой прикреплен файл.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lab_work_id", nullable = false)
    private LabWork labWork;
}
