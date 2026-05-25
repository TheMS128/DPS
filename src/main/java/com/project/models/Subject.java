package com.project.models;

import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.SubjectType;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Главная сущность учебной дисциплины (предмета).
 * <p>
 * Агрегирует весь образовательный контент (лекции, тесты, лабы),
 * а также управляет доступом академических групп и преподавателей.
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
@Table(name = "subjects")
public class Subject {

    /**
     * Уникальный идентификатор учебной дисциплины.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Название предмета.
     */
    @Column(nullable = false)
    private String title;

    /**
     * Описание или требования к курсу.
     */
    @Column(columnDefinition = "TEXT")
    private String description;

    /**
     * Статус видимости предмета для студентов.
     */
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private ContentStatus status = ContentStatus.HIDDEN;

    /**
     * Классификация предмета (Курсовой, Практика, Стандарт).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, columnDefinition = "varchar(255) default 'STANDARD'")
    @Builder.Default
    private SubjectType subjectType = SubjectType.STANDARD;

    /**
     * Форма итогового контроля (Зачет, Экзамен).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_type", nullable = false)
    @Builder.Default
    private AssessmentType assessmentType = AssessmentType.CREDIT;

    /**
     * Список лекций по предмету.
     */
    @OneToMany(mappedBy = "subject", cascade = CascadeType.ALL)
    @Builder.Default
    private List<Lecture> lectures = new ArrayList<>();

    /**
     * Список тестов для контроля знаний.
     */
    @OneToMany(mappedBy = "subject", cascade = CascadeType.ALL)
    @Builder.Default
    private List<Test> tests = new ArrayList<>();

    /**
     * Набор групп, студенты которых могут проходить обучение по курсу.
     */
    @ManyToMany
    @JoinTable(
            name = "subjects_groups",
            joinColumns = @JoinColumn(name = "subject_id"),
            inverseJoinColumns = @JoinColumn(name = "group_id")
    )
    @Builder.Default
    private Set<Group> enrolledGroups = new HashSet<>();

    /**
     * Преподаватели, наделенные правами на управление контентом и ведомостями.
     */
    @ManyToMany
    @JoinTable(
            name = "subjects_users",
            joinColumns = @JoinColumn(name = "subject_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    @Builder.Default
    private Set<User> teachers = new HashSet<>();

    /**
     * Список лабораторных и практических работ курса.
     */
    @OneToMany(mappedBy = "subject", cascade = CascadeType.ALL)
    @Builder.Default
    private List<LabWork> labWorks = new ArrayList<>();
}
