package com.project.repositories;

import com.project.models.User;
import com.project.models.enums.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Компонент слоя доступа к данным для сущности User.
 * <p>
 * Является ядром аутентификации (интеграция со Spring Security)
 * и управления контингентом университета.
 *
 * @author Anonymous
 * @version 1.0
 */
@Repository
public interface UserRepository extends JpaRepository<User, String> {

    /**
     * Находит пользователя по email для авторизации.
     * <p>
     *
     * @param email адрес электронной почты.
     * @return Optional с сущностью пользователя и предзагруженной группой.
     */
    @EntityGraph(attributePaths = {"group"})
    Optional<User> findByEmail(String email);

    /**
     * Находит пользователя и блокирует его строку до конца транзакции.
     * <p>
     * Так действия одного пользователя, где важен порядок (старт и отправка теста, сдача работы), идут по очереди.
     *
     * @param email адрес электронной почты.
     * @return Optional с сущностью пользователя.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.email = :email")
    Optional<User> findByEmailForUpdate(@Param("email") String email);

    /**
     * Возвращает список пользователей с указанной ролью.
     * <p>
     *
     * @param role роль пользователя в системе.
     * @return отсортированный по ФИО список пользователей.
     */
    @EntityGraph(attributePaths = {"group"})
    List<User> findByRoleOrderByFullNameAsc(Role role);

    /**
     * Выполняет поиск пользователей по частичному совпадению имени или email.
     * <p>
     *
     * @param role         роль пользователя.
     * @param searchString строка поиска в нижнем регистре.
     * @return список найденных пользователей.
     */
    @EntityGraph(attributePaths = {"group"})
    @Query("SELECT u FROM User u WHERE u.role = :role AND (LOWER(u.fullName) LIKE %:searchString% OR LOWER(u.email) LIKE %:searchString%)")
    List<User> findByRoleAndSearchString(@Param("role") Role role, @Param("searchString") String searchString);

    /**
     * Находит всех студентов, закрепленных за академической группой.
     * <p>
     *
     * @param groupId идентификатор группы.
     * @return список студентов.
     */
    @EntityGraph(attributePaths = {"group"})
    List<User> findByGroupId(Long groupId);

    /**
     * Проверяет уникальность электронной почты при регистрации.
     * <p>
     *
     * @param email email для проверки.
     * @return true, если почта уже зарегистрирована.
     */
    boolean existsByEmail(String email);
}
