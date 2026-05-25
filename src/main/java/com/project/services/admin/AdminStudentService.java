package com.project.services.admin;

import com.project.dto.admin.student.CreateStudentDto;
import com.project.dto.admin.student.EditStudentDto;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.GroupRepository;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Сервис административной панели для управления студентами.
 * <p>
 * Инкапсулирует бизнес-логику создания, редактирования и удаления
 * учетных записей студентов, а также их привязку к академическим группам.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminStudentService {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Выполняет поиск пользователей по роли и вхождению строки в имя или email.
     * <p>
     * Обращается к репозиторию для выборки данных. Если строка поиска пуста или равна null,
     * возвращается полный список пользователей с указанной ролью. В противном случае
     * применяется фильтрация без учета регистра.
     *
     * @param role         роль для поиска (обычно ROLE_STUDENT).
     * @param searchString фрагмент текста для фильтрации.
     * @return список найденных пользователей.
     */
    @Transactional(readOnly = true)
    public List<User> searchUsersByRole(Role role, String searchString) {
        if (searchString == null || searchString.isBlank()) {
            log.debug("Fetching all users with role: {}", role);
            return userRepository.findByRoleOrderByFullNameAsc(role);
        }
        log.info("Searching for users with role {} by string: '{}'", role, searchString);
        return userRepository.findByRoleAndSearchString(role, searchString.trim().toLowerCase());
    }

    /**
     * Создает новую учетную запись студента и привязывает её к учебной группе.
     * <p>
     * Выполняет безопасное хеширование переданного пароля и сохраняет новую сущность
     * пользователя в базу данных. Если в DTO передан идентификатор группы,
     * автоматически устанавливает двунаправленную связь.
     *
     * @param dto данные для регистрации нового студента.
     */
    @Transactional
    public void createStudent(CreateStudentDto dto) {
        log.info("Registering new student with email: {}", dto.getEmail());
        User student = User.builder()
                .email(dto.getEmail())
                .password(passwordEncoder.encode(dto.getPassword()))
                .fullName(dto.getFullName())
                .description(dto.getDescription())
                .role(Role.ROLE_STUDENT)
                .build();

        if (dto.getGroupId() != null) {
            groupRepository.findById(dto.getGroupId()).ifPresent(group -> {
                student.setGroup(group);
                log.debug("Student linked to group ID: {}", group.getId());
            });
        }

        userRepository.save(student);
        log.info("Student successfully created with UUID: {}", student.getId());
    }

    /**
     * Собирает данные студента в объект DTO для отображения в форме редактирования.
     * <p>
     * Извлекает сущность пользователя из базы данных по его идентификатору и выполняет
     * маппинг её полей в объект передачи данных (DTO).
     *
     * @param id уникальный идентификатор студента (UUID).
     * @return объект EditStudentDto с текущими данными профиля.
     * @throws java.util.NoSuchElementException если пользователь с указанным ID не найден в базе данных.
     */
    @Transactional(readOnly = true)
    public EditStudentDto getStudentEditDto(String id) {
        log.debug("Fetching edit DTO for student UUID: {}", id);
        User student = userRepository.findById(id).orElseThrow();
        return EditStudentDto.builder()
                .id(student.getId()).fullName(student.getFullName())
                .email(student.getEmail()).description(student.getDescription())
                .groupId(student.getGroup() != null ? student.getGroup().getId() : null)
                .build();
    }

    /**
     * Обновляет данные существующего профиля студента.
     * <p>
     * Загружает текущую сущность из БД, обновляет базовые текстовые поля и привязку к группе.
     * Хэш пароля перезаписывается только в том случае, если новый пароль был явно передан в DTO.
     *
     * @param dto объект с обновленными данными профиля студента.
     * @throws java.util.NoSuchElementException если обновляемый пользователь не найден в базе данных.
     */
    @Transactional
    public void updateStudent(EditStudentDto dto) {
        log.info("Updating student profile for UUID: {}", dto.getId());
        User student = userRepository.findById(dto.getId()).orElseThrow();

        student.setFullName(dto.getFullName());
        student.setEmail(dto.getEmail());
        student.setDescription(dto.getDescription());
        student.setGroup(dto.getGroupId() != null ? groupRepository.findById(dto.getGroupId()).orElse(null) : null);

        if (dto.getPassword() != null && !dto.getPassword().trim().isEmpty()) {
            student.setPassword(passwordEncoder.encode(dto.getPassword()));
            log.debug("Password updated for student UUID: {}", dto.getId());
        }

        userRepository.save(student);
        log.info("Student UUID: {} successfully updated", dto.getId());
    }

    /**
     * Выполняет быструю смену учебной группы для конкретного студента.
     * <p>
     * Позволяет изменить академическую привязку без необходимости полного обновления
     * профиля. Если передан null вместо ID группы, студент отвязывается от текущей группы.
     *
     * @param studentId       уникальный идентификатор студента (UUID).
     * @param selectedGroupId идентификатор новой учебной группы (может быть null).
     * @throws java.util.NoSuchElementException если студент или целевая группа не найдены.
     */
    @Transactional
    public void updateStudentGroup(String studentId, Long selectedGroupId) {
        log.info("Moving student UUID: {} to group ID: {}", studentId, selectedGroupId);
        User student = userRepository.findById(studentId).orElseThrow();
        student.setGroup(selectedGroupId != null ? groupRepository.findById(selectedGroupId).orElseThrow() : null);
        userRepository.save(student);
        log.info("Membership updated for student UUID: {}", studentId);
    }

    /**
     * Удаляет учетную запись пользователя из системы.
     * <p>
     * Инициирует процесс полного удаления профиля студента из базы данных.
     * В случае нарушения ограничений внешних ключей пробрасывает исключение наверх.
     *
     * @param id уникальный идентификатор пользователя (UUID).
     * @throws RuntimeException если в процессе удаления возникает ошибка нарушения целостности БД.
     */
    @Transactional
    public void deleteUser(String id) {
        log.info("Initiating manual deletion of user UUID: {}", id);
        try {
            userRepository.deleteById(id);
            log.info("User UUID: {} successfully removed from database", id);
        } catch (Exception e) {
            log.error("Critical error during user UUID: {} deletion. Reason: {}", id, e.getMessage());
            throw new RuntimeException("Failed to delete user", e);
        }
    }

    /**
     * Проверяет наличие пользователя с указанным адресом электронной почты.
     * <p>
     * Выполняет запрос к базе данных для проверки уникальности email,
     * чтобы предотвратить дублирование логинов при регистрации новых аккаунтов.
     *
     * @param email адрес электронной почты для проверки.
     * @return true, если адрес уже используется в системе, иначе false.
     */
    @Transactional(readOnly = true)
    public boolean isEmailTaken(String email) {
        boolean taken = userRepository.existsByEmail(email);
        if (taken) {
            log.warn("Validation failed: email {} is already registered in the system", email);
        }
        return taken;
    }
}
