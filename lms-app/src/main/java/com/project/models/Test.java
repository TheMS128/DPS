package com.project.models;

import com.project.models.enums.ContentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Сущность тестового задания.
 * <p>
 * Обеспечивает проведение контрольных срезов знаний,
 * устанавливая ограничения по времени, попыткам и дедлайну.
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
@Table(name = "tests")
public class Test {

    /**
     * Уникальный идентификатор теста.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Название тестирования.
     */
    @Column(nullable = false)
    private String title;

    /**
     * Крайний срок прохождения теста.
     */
    private LocalDateTime deadline;

    /**
     * Ограничение времени на прохождение (в минутах).
     */
    private Integer timeLimitMinutes;

    /**
     * Доступное количество попыток сдачи.
     */
    private Integer maxAttempts;

    /**
     * Статус видимости теста (опубликован/скрыт).
     */
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private ContentStatus status = ContentStatus.HIDDEN;

    /**
     * Признак обязательности теста для получения итоговой аттестации.
     */
    @Column(name = "is_mandatory", nullable = false, columnDefinition = "boolean default true")
    @Builder.Default
    private Boolean isMandatory = true;

    /**
     * Предмет, к которому относится тест.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    /**
     * Список вопросов, входящих в данный тест.
     */
    @OneToMany(mappedBy = "test", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @Builder.Default
    private List<Question> questions = new ArrayList<>();
}
