package com.project.models;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Сущность учебной академической группы.
 * <p>
 * Объединяет студентов для массового назначения курсов
 * и контроля прав доступа к учебным материалам.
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
@Table(name = "groups")
public class Group {

    /**
     * Уникальный идентификатор группы.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Официальное наименование (шифр) учебной группы.
     */
    @Column(nullable = false)
    private String groupName;

    /**
     * Список студентов, числящихся в данной группе.
     */
    @OneToMany(mappedBy = "group")
    @ToString.Exclude
    @Builder.Default
    private List<User> students = new ArrayList<>();

    /**
     * Список учебных предметов, доступных данной группе.
     */
    @ManyToMany(mappedBy = "enrolledGroups")
    @ToString.Exclude
    @Builder.Default
    private List<Subject> subjects = new ArrayList<>();
}
