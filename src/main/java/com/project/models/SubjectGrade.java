package com.project.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Сущность для хранения итоговой оценки студента по предмету.
 * <p>
 * Является строкой электронной ведомости. Хранит автоматически рассчитанный
 * системой балл, ручные корректировки преподавателя и статус подписания.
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
@Table(name = "subject_grades", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"subject_id", "student_id"})
})
public class SubjectGrade {

    /**
     * Уникальный идентификатор записи оценки.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Учебная дисциплина (предмет).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    /**
     * Студент, которому выставляется оценка.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    /**
     * Автоматически рассчитанный системой балл (сумма тестов и лаб).
     */
    @Column(name = "calculated_score")
    private Float calculatedScore;

    /**
     * Ручная оценка преподавателя, переопределяющая автоматический расчет.
     */
    @Column(name = "manual_score")
    private Float manualScore;

    /**
     * Итоговая оценка прописью (например, "5 (Отлично)", "Зачтено").
     */
    @Column(name = "final_grade_text")
    private String finalGradeText;

    /**
     * Комментарий преподавателя при ручном изменении балла.
     */
    @Column(name = "teacher_comment", columnDefinition = "TEXT")
    private String teacherComment;

    /**
     * Флаг утверждения (заморозки) оценки.
     */
    @Column(name = "is_signed", nullable = false)
    @Builder.Default
    private Boolean isSigned = false;

    /**
     * Дата и время подписания ведомости.
     */
    @Column(name = "signed_at")
    private LocalDateTime signedAt;

    /**
     * Преподаватель, который утвердил оценку.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "signed_by_teacher_id")
    private User signedByTeacher;
}
