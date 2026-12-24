package com.project.models;

import com.project.models.enums.QuestionType;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Сущность тестового вопроса.
 * <p>
 * Поддерживает различные типы контроля знаний (выбор из списка,
 * свободный ответ с ИИ-проверкой) и содержит ценность в баллах.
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
@Table(name = "questions")
public class Question {

    /**
     * Уникальный идентификатор вопроса.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Текст или формулировка вопроса.
     */
    @Column(columnDefinition = "TEXT", nullable = false)
    private String text;

    /**
     * Тип вопроса (SINGLE, MULTIPLE, OPEN).
     */
    @Enumerated(EnumType.STRING)
    private QuestionType type;

    /**
     * Количество баллов, начисляемых за правильный ответ.
     */
    private Integer points;

    /**
     * Эталонный текстовый ответ для вопросов открытого типа.
     */
    @Column(columnDefinition = "TEXT")
    private String referenceAnswer;

    /**
     * Тест, в состав которого входит вопрос.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_id", nullable = false)
    private Test test;

    /**
     * Список предложенных вариантов ответа (для закрытых типов вопросов).
     */
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<AnswerOption> answerOptions = new ArrayList<>();
}
