package com.project.repositories;

import com.project.models.Group;
import com.project.models.Subject;
import com.project.models.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Компонент слоя доступа к данным для сущности Group.
 * <p>
 * Управляет учебными группами студентов и обеспечивает проверку
 * доступов групп к учебным предметам.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface GroupRepository extends JpaRepository<Group, Long> {

    /**
     * Проверяет наличие связи между конкретным студентом и предметом через учебную группу.
     * <p>
     *
     * @param student сущность пользователя (должна иметь роль STUDENT).
     * @param subject сущность учебного предмета.
     * @return true, если студент состоит в группе, которой назначен данный предмет.
     */
    boolean existsByStudentsContainingAndSubjectsContaining(User student, Subject subject);

    /**
     * Выполняет поиск учебных групп по фрагменту названия без учета регистра.
     * <p>
     *
     * @param groupName строка для поиска в названии группы.
     * @return список найденных групп с загруженной коллекцией студентов.
     */
    @EntityGraph(attributePaths = {"students"})
    List<Group> findByGroupNameContainingIgnoreCase(String groupName);

    /**
     * Возвращает полный список групп, отсортированный по названию.
     * <p>
     *
     * @return отсортированный список всех групп с предзагруженными данными студентов.
     */
    @EntityGraph(attributePaths = {"students"})
    List<Group> findAllByOrderByGroupNameAsc();

    /**
     * Проверяет, существует ли в системе группа с указанным названием.
     * <p>
     *
     * @param groupName название группы для проверки уникальности.
     * @return true, если имя группы уже занято.
     */
    boolean existsByGroupName(String groupName);

    /**
     * Находит все учебные группы, которым назначен указанный предмет.
     * <p>
     * Загружает связанную коллекцию студентов для оптимизации расчетов в ведомости.
     *
     * @param subject сущность предмета.
     * @return список групп с предзагруженными студентами.
     */
    @EntityGraph(attributePaths = {"students"})
    List<Group> findAllBySubjectsContaining(Subject subject);
}
