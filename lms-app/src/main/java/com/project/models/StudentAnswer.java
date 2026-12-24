package com.project.models;

import com.project.models.question.AnswerContent;
import com.project.models.question.QuestionContent;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;

/**
 * Вопрос попытки и ответ студента на него.
 * <p>
 * Создаётся при старте попытки и хранит копию вопроса, поэтому правка теста
 * не меняет начатые и завершённые попытки.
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
@Table(name = "student_answers", uniqueConstraints = @UniqueConstraint(
        name = "uk_student_answers_attempt_position", columnNames = {"test_attempt_id", "position"}))
public class StudentAnswer {

    /**
     * Уникальный идентификатор ответа студента.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Номер вопроса в попытке, с нуля.
     */
    @Column(nullable = false)
    private Integer position;

    /**
     * Текст вопроса на момент старта попытки.
     */
    @Column(columnDefinition = "TEXT", nullable = false)
    private String questionText;

    /**
     * Максимальный балл за вопрос на момент старта попытки.
     */
    @Column(nullable = false)
    private Integer maxPoints;

    /**
     * Содержимое вопроса на момент старта попытки, варианты — в порядке показа студенту.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private QuestionContent content;

    /**
     * Ответ студента; {@code null}, если ответа нет.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    private AnswerContent answer;

    /**
     * Заработанные баллы; {@code null}, пока попытка не проверена.
     */
    private Float pointsScored;

    /**
     * Исходный вопрос; {@code null}, если его удалили из теста.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Question question;

    /**
     * Попытка прохождения теста, в рамках которой дан ответ.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_attempt_id", nullable = false)
    private TestAttempt testAttempt;
}
