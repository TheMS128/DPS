package com.project.models;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Сущность для хранения ответа студента на конкретный вопрос теста.
 * <p>
 * Фиксирует выбор пользователя (чекбоксы/радиокнопки) или введенный текст,
 * а также количество заработанных баллов за этот вопрос.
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
@Table(name = "student_answers")
public class StudentAnswer {

    /**
     * Уникальный идентификатор ответа студента.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Заработанные студентом баллы за данный ответ.
     */
    private Float pointsScored;

    /**
     * Текстовый ответ, введенный студентом (для открытых вопросов).
     */
    @Column(columnDefinition = "TEXT")
    private String textAnswer;

    /**
     * Вопрос, на который был дан ответ.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    /**
     * Попытка прохождения теста, в рамках которой дан ответ.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_attempt_id", nullable = false)
    private TestAttempt testAttempt;

    /**
     * Выбранные студентом опции (для закрытых вопросов).
     */
    @ManyToMany
    @JoinTable(
            name = "student_answer_options",
            joinColumns = @JoinColumn(name = "student_answer_id"),
            inverseJoinColumns = @JoinColumn(name = "answer_option_id")
    )
    @Builder.Default
    private List<AnswerOption> selectedOptions = new ArrayList<>();
}
