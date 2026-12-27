package com.project.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Версия решения: то, что студент отправил за один раз, и оценка именно этих файлов.
 * <p>
 * После отправки меняются только оценка и комментарий преподавателя.
 */
@Getter
@Setter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "lab_submission_versions", uniqueConstraints = @UniqueConstraint(columnNames = {"submission_id", "number"}))
public class LabSubmissionVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submission_id", nullable = false, updatable = false)
    private LabSubmission submission;

    /**
     * Номер версии в решении, начиная с единицы.
     */
    @Column(nullable = false, updatable = false)
    private int number;

    @Column(name = "submission_time", nullable = false, updatable = false)
    private LocalDateTime submissionTime;

    /**
     * Отправлена ли версия после срока сдачи.
     */
    @Column(name = "is_late", nullable = false, updatable = false)
    private boolean late;

    /**
     * Балл преподавателя; {@code null}, пока версия не проверена.
     */
    private Float score;

    @Column(name = "teacher_comment", columnDefinition = "TEXT")
    private String teacherComment;

    @OneToMany(mappedBy = "version", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @Builder.Default
    private List<LabSubmissionFile> files = new ArrayList<>();
}
