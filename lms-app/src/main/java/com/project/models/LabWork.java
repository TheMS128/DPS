package com.project.models;

import com.project.models.enums.ContentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Сущность лабораторной/практической работы в рамках предмета.
 * <p>
 * Содержит задание, сроки выполнения, ограничения по оценкам
 * и списки методических файлов для студентов.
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
@Table(name = "lab_works")
public class LabWork {

    /**
     * Уникальный идентификатор лабораторной работы.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Заголовок работы.
     */
    @Column(nullable = false)
    private String title;

    /**
     * Описание задачи и требований к выполнению.
     */
    @Column(columnDefinition = "TEXT")
    private String description;

    /**
     * Крайний срок сдачи (Soft Deadline).
     */
    @Column
    private LocalDateTime deadline;

    /**
     * Максимально допустимый балл за выполнение работы.
     */
    @Column(name = "max_score", nullable = false)
    @Builder.Default
    private Integer maxScore = 100;

    /**
     * Флаг, указывающий на обязательность выполнения для получения допуска.
     */
    @Column(name = "is_mandatory", nullable = false, columnDefinition = "boolean default true")
    @Builder.Default
    private Boolean isMandatory = true;

    /**
     * Требования, по которым готовится черновик проверки. Пока их нет, черновики не готовятся.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    @Builder.Default
    private List<LabRequirement> requirements = List.of();

    /**
     * Можно ли студенту отправить новую версию решения после оценки.
     */
    @Column(name = "allow_changes_after_grading", nullable = false)
    private boolean allowChangesAfterGrading;

    /**
     * Статус видимости работы для студентов.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ContentStatus status = ContentStatus.HIDDEN;

    /**
     * Учебный предмет, к которому относится работа.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    /**
     * Список решений, отправленных студентами по данной работе.
     */
    @OneToMany(mappedBy = "labWork", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<LabSubmission> submissions = new ArrayList<>();

    /**
     * Список прикрепленных преподавателем методических файлов.
     */
    @OneToMany(mappedBy = "labWork", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<LabAttachment> attachments = new ArrayList<>();

    /**
     * Можно ли отправить ещё одну версию решения: после оценки — только с разрешения преподавателя.
     */
    public boolean acceptsNewVersion(LabSubmission submission) {
        return allowChangesAfterGrading || !submission.isGraded();
    }
}
