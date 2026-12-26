package com.project.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Сущность решения лабораторной работы, отправленного студентом.
 * <p>
 * Фиксирует факт сдачи задания, хранит оценку преподавателя
 * и привязывает загруженные студентом файлы.
 *
 * @author Anonymous
 * @version 1.0
 */
@Getter
@Setter
@Entity
@DynamicUpdate
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "lab_submissions")
public class LabSubmission {

    /**
     * Уникальный идентификатор попытки сдачи.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Фактическое время загрузки решения.
     */
    @Column(name = "submission_time", nullable = false)
    private LocalDateTime submissionTime;

    /**
     * Признак того, что работа загружена после установленного дедлайна.
     */
    @Column(name = "is_late", nullable = false)
    private Boolean isLate;

    /**
     * Балл, выставленный преподавателем за выполнение задания.
     */
    private Float score;

    /**
     * Замечания или комментарий преподавателя к работе.
     */
    @Column(name = "teacher_comment", columnDefinition = "TEXT")
    private String teacherComment;

    /**
     * Файлы заменены после оценки, и преподаватель с тех пор её не пересмотрел.
     */
    @Column(name = "changed_after_grading", nullable = false)
    private boolean changedAfterGrading;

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
     * Файлы (отчеты, исходные коды), прикрепленные студентом к решению.
     */
    @OneToMany(mappedBy = "submission", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<LabSubmissionFile> files = new ArrayList<>();
}
