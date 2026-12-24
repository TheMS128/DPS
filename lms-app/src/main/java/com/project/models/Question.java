package com.project.models;

import com.project.models.enums.QuestionType;
import com.project.models.question.QuestionContent;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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
     * Количество баллов, начисляемых за правильный ответ.
     */
    @Column(nullable = false)
    private Integer points;

    /**
     * Содержимое вопроса: варианты, эталон, настройки проверки. Определяет и вид вопроса.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private QuestionContent content;

    /**
     * Тест, в состав которого входит вопрос.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_id", nullable = false)
    private Test test;

    /**
     * Вид вопроса.
     */
    public QuestionType getType() {
        return content.type();
    }
}
