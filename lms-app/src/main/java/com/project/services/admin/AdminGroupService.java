package com.project.services.admin;

import com.project.dto.admin.group.CreateGroupDto;
import com.project.dto.admin.group.EditGroupDto;
import com.project.models.Group;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.GroupRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Сервис административной панели для управления академическими группами.
 * <p>
 * Отвечает за логику формирования учебных групп, привязку студентов
 * и безопасное каскадное удаление групп с очисткой связей в курсах.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminGroupService {

    private final GroupRepository groupRepository;
    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;

    /**
     * Получает полный список всех учебных групп в системе.
     * <p>
     * Возвращает все академические группы без фильтрации, отсортированные
     * по названию в алфавитном порядке для отображения в списках UI.
     *
     * @return список сущностей Group.
     */
    @Transactional(readOnly = true)
    public List<Group> getAllGroups() {
        log.debug("Fetching all academic groups");
        return groupRepository.findAllByOrderByGroupNameAsc();
    }

    /**
     * Выполняет поиск учебных групп по фрагменту их названия.
     * <p>
     * Если строка поиска пуста, метод делегирует выполнение к получению всех групп.
     * В противном случае обращается к репозиторию для фильтрации без учета регистра.
     *
     * @param searchString название или часть названия группы.
     * @return список подходящих под критерий групп.
     */
    @Transactional(readOnly = true)
    public List<Group> searchGroups(String searchString) {
        if (searchString == null || searchString.isBlank()) {
            return getAllGroups();
        }
        log.info("Searching for groups by string: '{}'", searchString);
        return groupRepository.findByGroupNameContainingIgnoreCase(searchString.trim());
    }

    /**
     * Проверяет уникальность названия учебной группы при создании.
     * <p>
     * Выполняет запрос к БД, чтобы предотвратить создание нескольких
     * групп с одинаковыми шифрами/названиями.
     *
     * @param groupName проверяемое название группы.
     * @return true, если название уже занято, иначе false.
     */
    @Transactional(readOnly = true)
    public boolean isGroupNameTaken(String groupName) {
        boolean taken = groupRepository.existsByGroupName(groupName);
        if (taken) {
            log.warn("Validation failed: group name '{}' already exists", groupName);
        }
        return taken;
    }

    /**
     * Получает список студентов, не имеющих привязки к какой-либо группе.
     * <p>
     * Фильтрует всех пользователей с ролью STUDENT, отбирая только тех,
     * у кого поле связи с учебной группой равно null.
     *
     * @return список свободных студентов.
     */
    @Transactional(readOnly = true)
    public List<User> getStudentsWithoutGroup() {
        log.debug("Fetching students without an assigned group");
        return userRepository.findByRoleOrderByFullNameAsc(Role.ROLE_STUDENT).stream()
                .filter(u -> u.getGroup() == null).collect(Collectors.toList());
    }

    /**
     * Формирует список студентов, доступных для включения в конкретную группу.
     * <p>
     * Объединяет в один список всех свободных студентов и тех студентов,
     * которые уже являются текущими участниками редактируемой группы.
     *
     * @param groupId идентификатор редактируемой учебной группы.
     * @return список студентов, доступных для выбора в UI-форме.
     */
    @Transactional(readOnly = true)
    public List<User> getStudentsForGroupEditing(Long groupId) {
        log.debug("Fetching eligible students for editing group ID: {}", groupId);
        return userRepository.findByRoleOrderByFullNameAsc(Role.ROLE_STUDENT).stream()
                .filter(u -> u.getGroup() == null || u.getGroup().getId().equals(groupId))
                .collect(Collectors.toList());
    }

    /**
     * Собирает DTO для отображения формы редактирования учебной группы.
     * <p>
     * Извлекает сущность из БД и преобразует список входящих в неё
     * студентов в список строковых идентификаторов (UUID).
     *
     * @param id идентификатор редактируемой группы.
     * @return заполненный объект EditGroupDto.
     * @throws java.util.NoSuchElementException если группа не найдена.
     */
    @Transactional(readOnly = true)
    public EditGroupDto getGroupEditDto(Long id) {
        log.debug("Fetching edit DTO for group ID: {}", id);
        Group group = groupRepository.findById(id).orElseThrow();
        return EditGroupDto.builder()
                .id(group.getId()).groupName(group.getGroupName())
                .selectedStudentIds(group.getStudents().stream().map(User::getId).collect(Collectors.toList()))
                .build();
    }

    /**
     * Создает новую академическую группу и зачисляет в неё студентов.
     * <p>
     * Сохраняет базовую сущность группы, после чего делегирует процесс привязки
     * переданных ID студентов внутреннему методу обработки связей.
     *
     * @param dto данные для создания группы и список участников.
     * @return идентификатор созданной группы.
     */
    @Transactional
    public Long createGroup(CreateGroupDto dto) {
        log.info("Creating new group with name: '{}'", dto.getGroupName());
        Group group = groupRepository.save(Group.builder().groupName(dto.getGroupName()).build());
        assignStudentsToGroup(group, dto.getSelectedStudentIds());
        log.info("Group '{}' successfully created with ID: {}", group.getGroupName(), group.getId());
        return group.getId();
    }

    /**
     * Обновляет название группы и полностью пересобирает её состав студентов.
     * <p>
     * Сравнивает текущий состав с переданным списком ID. Студенты, которых
     * нет в новом списке, лишаются привязки (group=null). Новые студенты зачисляются.
     *
     * @param dto объект с обновленными данными группы и новым составом участников.
     * @throws java.util.NoSuchElementException если редактируемая группа не найдена.
     */
    @Transactional
    public void updateGroup(EditGroupDto dto) {
        log.info("Updating group parameters for ID: {}", dto.getId());
        Group group = groupRepository.findById(dto.getId()).orElseThrow();
        group.setGroupName(dto.getGroupName());

        List<User> studentsToRemove = group.getStudents().stream()
                .filter(s -> !dto.getSelectedStudentIds().contains(s.getId()))
                .peek(s -> s.setGroup(null))
                .collect(Collectors.toList());

        if (!studentsToRemove.isEmpty()) {
            userRepository.saveAll(studentsToRemove);
            log.debug("Removed {} students from group ID: {}", studentsToRemove.size(), group.getId());
        }

        groupRepository.save(group);
        assignStudentsToGroup(group, dto.getSelectedStudentIds());
        log.info("Group ID: {} successfully updated", dto.getId());
    }

    /**
     * Удаляет учебную группу из системы с очисткой всех ссылочных зависимостей.
     * <p>
     * Перед удалением физической записи из базы, отвязывает от группы всех студентов
     * и удаляет саму группу из коллекций доступа учебных предметов (Many-to-Many).
     *
     * @param id идентификатор удаляемой группы.
     * @throws RuntimeException если в процессе удаления возникает ошибка базы данных.
     */
    @Transactional
    public void deleteGroup(Long id) {
        log.info("Initiating deletion of group ID: {}", id);
        try {
            Group group = groupRepository.findById(id).orElseThrow();

            group.getStudents().forEach(s -> s.setGroup(null));
            userRepository.saveAll(group.getStudents());

            List<Subject> owningSubjects = subjectRepository.findAll().stream()
                    .filter(s -> s.getEnrolledGroups().contains(group))
                    .peek(s -> s.getEnrolledGroups().remove(group))
                    .collect(Collectors.toList());

            if (!owningSubjects.isEmpty()) {
                subjectRepository.saveAll(owningSubjects);
                log.debug("Unlinked group ID: {} from {} subjects", id, owningSubjects.size());
            }

            groupRepository.delete(group);
            log.info("Group ID: {} successfully deleted", id);
        } catch (Exception e) {
            log.error("Failed to delete group ID: {}. Reason: {}", id, e.getMessage());
            throw new RuntimeException("Failed to delete group", e);
        }
    }

    /**
     * Выполняет пакетное (bulk) обновление состава студентов в указанной группе.
     * <p>
     * Эффективно синхронизирует списки, удаляя старых участников и привязывая новых
     * за минимальное число обращений к репозиторию пользователей.
     *
     * @param groupId    идентификатор целевой группы.
     * @param studentIds актуальный список идентификаторов студентов (UUID), которые должны в ней остаться.
     * @throws java.util.NoSuchElementException если целевая группа не найдена.
     */
    @Transactional
    public void updateGroupStudents(Long groupId, List<String> studentIds) {
        List<String> safeStudentIds = studentIds == null ? Collections.emptyList() : studentIds;
        log.info("Initiating bulk student update for group ID: {}. Target count: {}", groupId, safeStudentIds.size());

        Group group = groupRepository.findById(groupId).orElseThrow();
        List<User> currentStudents = group.getStudents();

        List<User> studentsToRemove = currentStudents.stream()
                .filter(s -> !safeStudentIds.contains(s.getId()))
                .peek(s -> s.setGroup(null))
                .collect(Collectors.toList());

        if (!studentsToRemove.isEmpty()) {
            userRepository.saveAll(studentsToRemove);
            log.debug("Unlinked {} old students from group ID: {}", studentsToRemove.size(), groupId);
        }

        if (!safeStudentIds.isEmpty()) {
            List<User> newStudents = userRepository.findAllById(safeStudentIds);
            newStudents.forEach(s -> s.setGroup(group));
            userRepository.saveAll(newStudents);
            log.debug("Linked {} current students to group ID: {}", newStudents.size(), groupId);
        }
        log.info("Bulk update completed for group ID: {}", groupId);
    }

    /**
     * Приватный вспомогательный метод для массовой привязки студентов к группе.
     * <p>
     * Находит пользователей по списку ID и устанавливает им переданную группу.
     *
     * @param group      сущность целевой группы.
     * @param studentIds список UUID студентов для зачисления.
     */
    private void assignStudentsToGroup(Group group, List<String> studentIds) {
        if (studentIds != null && !studentIds.isEmpty()) {
            List<User> students = userRepository.findAllById(studentIds);
            students.forEach(s -> s.setGroup(group));
            userRepository.saveAll(students);
            log.debug("Assigned {} students to group ID: {}", students.size(), group.getId());
        }
    }
}
