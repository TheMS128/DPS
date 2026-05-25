package com.project.models;

import jakarta.persistence.*;
import lombok.*;

/**
 * Сущность для хранения варианта ответа на тестовый вопрос.
 * <p>
 * Привязывается к конкретному вопросу и определяет, является ли
 * данный вариант правильным для автоматической проверки системой.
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
@Table(name = "answer_options")
public class AnswerOption {

    /**
     * Уникальный идентификатор варианта ответа.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Текст варианта ответа.
     */
    @Column(nullable = false)
    private String text;

    /**
     * Флаг, указывающий, является ли данный вариант правильным.
     */
    private Boolean isCorrect;

    /**
     * Порядковый номер для сортировки при выводе (если применимо).
     */
    private Integer orderIndex;

    /**
     * Вопрос, к которому относится данный вариант ответа.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;
}
