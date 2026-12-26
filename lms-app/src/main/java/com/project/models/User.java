package com.project.models;

import com.project.models.enums.Role;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Глобальная сущность пользователя платформы.
 * <p>
 * Является центральным объектом системы аутентификации.
 * В зависимости от роли (Role) выполняет функции студента, преподавателя или администратора.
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
@Table(name = "users")
public class User {

    /**
     * Уникальный строковый UUID пользователя.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    /**
     * Электронная почта, используемая в качестве логина.
     */
    @Column(unique = true, nullable = false)
    private String email;

    /**
     * Зашифрованный пароль для авторизации.
     */
    @Column(nullable = false)
    private String password;

    /**
     * Вход закрыт администратором.
     */
    @Column(nullable = false)
    private boolean blocked;

    /**
     * Роль, определяющая набор системных привилегий.
     */
    @Enumerated(EnumType.STRING)
    private Role role;

    /**
     * Полное имя (ФИО) пользователя.
     */
    private String fullName;

    /**
     * Дополнительная информация о пользователе (кафедра, должность).
     */
    @Column(columnDefinition = "TEXT")
    private String description;

    /**
     * Академическая группа (применимо только для ROLE_STUDENT).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private Group group;

    /**
     * Перечень предметов, закрепленных за лектором (для ROLE_TEACHER).
     */
    @ManyToMany(mappedBy = "teachers")
    @ToString.Exclude
    @Builder.Default
    private List<Subject> assignedSubjects = new ArrayList<>();

    /**
     * История попыток прохождения тестов (для ROLE_STUDENT).
     */
    @OneToMany(mappedBy = "student", cascade = CascadeType.ALL)
    @ToString.Exclude
    @Builder.Default
    private List<TestAttempt> testAttempts = new ArrayList<>();
}
