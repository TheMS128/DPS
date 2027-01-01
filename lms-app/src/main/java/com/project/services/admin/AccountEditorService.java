package com.project.services.admin;

import com.project.dto.admin.deanery.CreateDeaneryDto;
import com.project.dto.admin.deanery.EditDeaneryDto;
import com.project.dto.admin.student.CreateStudentDto;
import com.project.dto.admin.student.EditStudentDto;
import com.project.dto.admin.teacher.CreateTeacherDto;
import com.project.dto.admin.teacher.EditTeacherDto;
import com.project.dto.api.AccountDto;
import com.project.dto.api.AccountDto.AccountSubjectDto;
import com.project.dto.api.AccountFormDto;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.GroupRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Учётные записи для мобильного приложения: общая форма для трёх ролей поверх сервисов веб-версии.
 * Запись администратора создаётся при развёртывании сервера и здесь не меняется.
 */
@Service
@RequiredArgsConstructor
public class AccountEditorService {

    private static final int MAX_LENGTH = 255;

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final SubjectRepository subjectRepository;
    private final AdminUserService userService;
    private final AdminStudentService studentService;
    private final AdminTeacherService teacherService;
    private final AdminDeaneryService deaneryService;
    private final Validator validator;

    /**
     * @param search часть ФИО или адреса почты; без неё возвращаются все
     */
    @Transactional(readOnly = true)
    public List<AccountDto> find(Role role, @Nullable String search) {
        checkRole(role);
        return userService.searchUsersByRole(role, search).stream()
                .sorted(Comparator.comparing(User::getFullName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .map(user -> toDto(user, role == Role.ROLE_TEACHER ? user.getAssignedSubjects() : List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountDto get(String id) {
        User user = findEditable(id);
        return toDto(user, user.getRole() == Role.ROLE_TEACHER
                ? subjectRepository.findByTeachersContainingOrderByTitleAsc(user) : List.of());
    }

    /**
     * @return идентификатор созданной записи
     * @throws IllegalArgumentException если форма заполнена неверно
     * @throws IllegalStateException    если адрес почты занят
     */
    @Transactional
    public String create(AccountFormDto form) {
        checkRole(form.role());
        String fullName = checkName(form.fullName());
        String email = checkEmail(form.email());
        check("password", form.password());
        checkLinks(form);
        checkEmailIsFree(email);

        return switch (form.role()) {
            case ROLE_STUDENT -> {
                CreateStudentDto dto = new CreateStudentDto();
                dto.setFullName(fullName);
                dto.setEmail(email);
                dto.setPassword(form.password());
                dto.setDescription(form.description());
                dto.setGroupId(form.groupId());
                yield studentService.createStudent(dto);
            }
            case ROLE_TEACHER -> {
                CreateTeacherDto dto = new CreateTeacherDto();
                dto.setFullName(fullName);
                dto.setEmail(email);
                dto.setPassword(form.password());
                dto.setDescription(form.description());
                dto.setSelectedSubjectIds(form.subjectIds());
                yield teacherService.createTeacher(dto);
            }
            case ROLE_DEANERY -> {
                CreateDeaneryDto dto = new CreateDeaneryDto();
                dto.setFullName(fullName);
                dto.setEmail(email);
                dto.setPassword(form.password());
                dto.setDescription(form.description());
                yield deaneryService.createDeanery(dto);
            }
            case ROLE_ADMIN -> throw new AccessDeniedException("Запись администратора создаётся на сервере");
        };
    }

    /**
     * Новый пароль или адрес почты завершает сеансы пользователя.
     *
     * @throws IllegalArgumentException если форма заполнена неверно
     * @throws IllegalStateException    если адрес почты занят
     */
    @Transactional
    public void update(String id, AccountFormDto form) {
        User user = findEditable(id);
        if (form.role() != user.getRole()) {
            throw new IllegalArgumentException("Роль учётной записи изменить нельзя.");
        }
        String fullName = checkName(form.fullName());
        String email = checkEmail(form.email());
        if (form.password() != null && !form.password().isBlank()) {
            check("password", form.password());
        }
        checkLinks(form);
        if (!email.equals(user.getEmail())) {
            checkEmailIsFree(email);
        }

        switch (user.getRole()) {
            case ROLE_STUDENT -> studentService.updateStudent(EditStudentDto.builder()
                    .id(id).fullName(fullName).email(email).password(form.password())
                    .description(form.description()).groupId(form.groupId()).build());
            case ROLE_TEACHER -> teacherService.updateTeacher(EditTeacherDto.builder()
                    .id(id).fullName(fullName).email(email).password(form.password())
                    .description(form.description()).selectedSubjectIds(form.subjectIds()).build());
            case ROLE_DEANERY -> {
                EditDeaneryDto dto = new EditDeaneryDto();
                dto.setId(id);
                dto.setFullName(fullName);
                dto.setEmail(email);
                dto.setPassword(form.password());
                dto.setDescription(form.description());
                deaneryService.updateDeanery(dto);
            }
            case ROLE_ADMIN -> throw new AccessDeniedException("Запись администратора меняется на сервере");
        }
    }

    /**
     * Без транзакции: отказ базы приходит при её фиксации.
     *
     * @throws IllegalStateException если у пользователя есть работы, результаты тестов или оценки
     */
    public void delete(String id) {
        User user = findEditable(id);
        if (user.getRole() == Role.ROLE_TEACHER) {
            AdminSelection.delete(() -> teacherService.deleteTeacher(id),
                    "Удалить преподавателя нельзя: есть утверждённые им оценки или его работы. "
                            + "Чтобы закрыть вход, заблокируйте учётную запись.");
            return;
        }
        String refusal = "Удалить пользователя нельзя: есть его работы, результаты тестов или оценки. "
                + "Чтобы закрыть вход, заблокируйте учётную запись.";
        try {
            AdminSelection.delete(() -> userService.deleteUser(id), refusal);
        } catch (IllegalStateException exception) {
            // Сервис отказывает по-английски, если есть попытки тестов.
            throw new IllegalStateException(refusal, exception);
        }
    }

    private User findEditable(String id) {
        User user = userRepository.findById(id).orElseThrow();
        if (user.getRole() == Role.ROLE_ADMIN) {
            throw new AccessDeniedException("Запись администратора меняется на сервере");
        }
        return user;
    }

    private void checkLinks(AccountFormDto form) {
        if (form.role() == Role.ROLE_STUDENT && form.groupId() != null && !groupRepository.existsById(form.groupId())) {
            throw new IllegalArgumentException("Группа не найдена. Обновите экран и выберите заново.");
        }
        if (form.role() == Role.ROLE_TEACHER) {
            AdminSelection.check(form.subjectIds(), subjectRepository::findAllById, "предметов");
        }
    }

    private void checkEmailIsFree(String email) {
        if (userService.isEmailTaken(email)) {
            throw new IllegalStateException("Адрес почты уже занят.");
        }
    }

    private String checkName(@Nullable String fullName) {
        return checkLength(check("fullName", fullName), "ФИО");
    }

    private String checkEmail(@Nullable String email) {
        return checkLength(check("email", email), "Адрес почты");
    }

    /**
     * Проверяет значение по правилам формы веб-версии.
     */
    private String check(String field, @Nullable String value) {
        String result = value == null ? "" : value.strip();
        validator.validateValue(CreateStudentDto.class, field, field.equals("password") ? value : result).stream()
                .findFirst()
                .ifPresent(violation -> {
                    throw new IllegalArgumentException(violation.getMessage() + ".");
                });
        return result;
    }

    private static String checkLength(String value, String field) {
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException(field + ": не больше " + MAX_LENGTH + " символов.");
        }
        return value;
    }

    private static void checkRole(@Nullable Role role) {
        if (role == null || role == Role.ROLE_ADMIN) {
            throw new IllegalArgumentException("Выберите роль: студент, преподаватель или сотрудник деканата.");
        }
    }

    private static AccountDto toDto(User user, List<Subject> subjects) {
        return new AccountDto(user.getId(), user.getRole(), user.getFullName(), user.getEmail(), user.getDescription(),
                user.isBlocked(),
                user.getGroup() == null ? null : user.getGroup().getId(),
                user.getGroup() == null ? null : user.getGroup().getGroupName(),
                subjects.stream()
                        .sorted(Comparator.comparing(Subject::getTitle, String.CASE_INSENSITIVE_ORDER))
                        .map(subject -> new AccountSubjectDto(subject.getId(), subject.getTitle()))
                        .toList());
    }
}
