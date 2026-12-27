package com.project.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Решение лабораторной работы: одно на студента и работу.
 * <p>
 * Каждая отправка файлов — новая версия, прежние остаются как были.
 */
@Getter
@Setter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "lab_submissions", uniqueConstraints = @UniqueConstraint(columnNames = {"lab_work_id", "student_id"}))
public class LabSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Сдаваемая лабораторная работа.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lab_work_id", nullable = false)
    private LabWork labWork;

    /**
     * Студент, отправивший решение.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    /**
     * Версии от первой к последней.
     */
    @OneToMany(mappedBy = "submission", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("number")
    @Builder.Default
    private List<LabSubmissionVersion> versions = new ArrayList<>();

    /**
     * Добавляет новую версию без файлов.
     */
    public LabSubmissionVersion addVersion(LocalDateTime submissionTime, boolean late) {
        LabSubmissionVersion version = LabSubmissionVersion.builder().submission(this).number(versions.size() + 1)
                .submissionTime(submissionTime).late(late).build();
        versions.add(version);
        return version;
    }

    /**
     * Проверена ли хотя бы одна версия.
     */
    public boolean isGraded() {
        return versions.stream().anyMatch(version -> version.getScore() != null);
    }

    /**
     * Действующая оценка: у последней проверенной версии. Если проверенных нет — {@code null}.
     */
    public Float getScore() {
        return versions.reversed().stream()
                .filter(version -> version.getScore() != null)
                .findFirst()
                .map(LabSubmissionVersion::getScore)
                .orElse(null);
    }
}
