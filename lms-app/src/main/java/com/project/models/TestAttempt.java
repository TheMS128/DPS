package com.project.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Сущность попытки прохождения теста студентом.
 * <p>
 * Фиксирует начало и окончание тестирования, а также
 * хранит общую сумму набранных баллов за сессию.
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
@Table(name = "test_attempts")
public class TestAttempt {

    /**
     * Уникальный идентификатор попытки тестирования.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Дата и время инициализации теста.
     */
    private LocalDateTime startTime;

    /**
     * Фактическое время завершения или отправки результатов.
     */
    private LocalDateTime endTime;

    /**
     * Итоговая сумма набранных баллов за попытку.
     */
    private Float score;

    /**
     * Флаг завершения попытки (результаты зафиксированы).
     */
    private Boolean isCompleted;

    /**
     * Тест, который проходит студент.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_id", nullable = false)
    private Test test;

    /**
     * Пользователь (студент), выполняющий тестирование.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    /**
     * Подробные ответы студента на каждый вопрос в рамках попытки.
     */
    @OneToMany(mappedBy = "testAttempt", cascade = CascadeType.ALL)
    @OrderBy("position")
    @Builder.Default
    private List<StudentAnswer> studentAnswers = new ArrayList<>();
}
