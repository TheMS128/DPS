package com.project.services.admin;

import com.project.dto.admin.teacher.CreateTeacherDto;
import com.project.dto.admin.teacher.EditTeacherDto;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import com.project.services.UserSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Сервис административной панели для управления преподавателями.
 * <p>
 * Обеспечивает бизнес-логику создания профилей лекторов, их безопасное удаление
 * с очисткой связей и синхронизацию прав доступа к учебным предметам.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminTeacherService {

    private final UserRepository userRepository;
    private final SubjectRepository subjectRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserSessionService sessionService;

    /**
     * Собирает данные преподавателя в DTO для отображения формы редактирования.
     * <p>
     * Извлекает информацию о лекторе из БД и преобразует её в объект передачи данных,
     * включая список идентификаторов закрепленных за ним учебных дисциплин.
     *
     * @param id уникальный идентификатор преподавателя (UUID).
     * @return заполненный объект EditTeacherDto с актуальными данными.
     * @throws java.util.NoSuchElementException если преподаватель с указанным ID не найден.
     */
    @Transactional(readOnly = true)
    public EditTeacherDto getTeacherEditDto(String id) {
        log.debug("Fetching edit DTO for teacher UUID: {}", id);
        User teacher = userRepository.findById(id).orElseThrow();
        return EditTeacherDto.builder()
                .id(teacher.getId())
                .fullName(teacher.getFullName())
                .email(teacher.getEmail())
                .description(teacher.getDescription())
                .selectedSubjectIds(teacher.getAssignedSubjects().stream().map(Subject::getId).collect(Collectors.toList()))
                .build();
    }

    /**
     * Создает новую учетную запись преподавателя и привязывает её к выбранным предметам.
     * <p>
     * Шифрует пароль пользователя и сохраняет профиль в базе данных с ролью TEACHER.
     * Затем вызывает внутренний метод для синхронизации связей Many-to-Many с предметами.
     *
     * @param dto данные регистрационной формы нового преподавателя.
     * @return идентификатор созданной записи.
     */
    @Transactional
    public String createTeacher(CreateTeacherDto dto) {
        log.info("Creating new teacher account with email: {}", dto.getEmail());
        User teacher = User.builder()
                .email(dto.getEmail())
                .password(passwordEncoder.encode(dto.getPassword()))
                .fullName(dto.getFullName())
                .description(dto.getDescription())
                .role(Role.ROLE_TEACHER)
                .build();

        userRepository.save(teacher);
        updateTeacherSubjectsInternal(teacher, dto.getSelectedSubjectIds());
        log.info("Teacher successfully created with UUID: {}", teacher.getId());
        return teacher.getId();
    }

    /**
     * Обновляет профиль существующего преподавателя и список его дисциплин.
     * <p>
     * Загружает лектора из базы, обновляет текстовые метаданные и переназначает предметы.
     * Пароль обновляется исключительно в случае его явного наличия в DTO.
     *
     * @param dto объект с обновленными данными профиля преподавателя.
     * @throws java.util.NoSuchElementException если обновляемый пользователь не найден в базе.
     */
    @Transactional
    public void updateTeacher(EditTeacherDto dto) {
        log.info("Updating teacher profile for UUID: {}", dto.getId());
        User teacher = userRepository.findById(dto.getId()).orElseThrow();

        boolean passwordChanged = dto.getPassword() != null && !dto.getPassword().trim().isEmpty();
        if (passwordChanged || !teacher.getEmail().equals(dto.getEmail())) {
            sessionService.closeAfterCommit(teacher);
        }

        teacher.setFullName(dto.getFullName());
        teacher.setEmail(dto.getEmail());
        teacher.setDescription(dto.getDescription());

        if (passwordChanged) {
            teacher.setPassword(passwordEncoder.encode(dto.getPassword()));
            log.debug("Password updated for teacher UUID: {}", dto.getId());
        }

        updateTeacherSubjectsInternal(teacher, dto.getSelectedSubjectIds());
        userRepository.save(teacher);
        log.info("Teacher UUID: {} successfully updated", dto.getId());
    }

    /**
     * Удаляет учетную запись преподавателя с предварительной очисткой зависимостей.
     * <p>
     * Перед удалением профиля находит все предметы, за которыми закреплен данный преподаватель,
     * и разрывает с ними связи (Many-to-Many), чтобы избежать ошибок внешних ключей.
     *
     * @param id уникальный идентификатор преподавателя (UUID).
     * @throws RuntimeException если в процессе удаления возникает ошибка базы данных.
     */
    @Transactional
    public void deleteTeacher(String id) {
        log.info("Initiating deletion of teacher UUID: {}", id);
        try {
            User teacher = userRepository.findById(id).orElseThrow();
            List<Subject> subjects = subjectRepository.findByTeachersContainingOrderByTitleAsc(teacher);

            subjects.forEach(s -> s.getTeachers().remove(teacher));
            subjectRepository.saveAll(subjects);
            log.debug("Unlinked teacher UUID: {} from {} subjects", id, subjects.size());

            userRepository.delete(teacher);
            sessionService.closeAfterCommit(teacher);
            log.info("Teacher UUID: {} successfully deleted", id);
        } catch (Exception e) {
            log.error("Critical error during teacher UUID: {} deletion. Reason: {}", id, e.getMessage());
            throw new RuntimeException("Failed to delete teacher", e);
        }
    }

    /**
     * Синхронизирует список предметов преподавателя по переданным идентификаторам.
     * <p>
     * Загружает профиль лектора по UUID и вызывает внутреннюю логику пакетного
     * обновления связей. Используется для быстрого обновления прав из таблицы UI.
     *
     * @param teacherId  уникальный идентификатор целевого преподавателя (UUID).
     * @param subjectIds новый массив идентификаторов предметов для закрепления.
     * @throws java.util.NoSuchElementException если преподаватель не найден.
     */
    @Transactional
    public void updateTeacherSubjects(String teacherId, List<Long> subjectIds) {
        log.info("Updating subjects for teacher UUID: {}", teacherId);
        User teacher = userRepository.findById(teacherId).orElseThrow();
        updateTeacherSubjectsInternal(teacher, subjectIds);
    }

    /**
     * Приватный метод синхронизации связей преподавателя с учебными курсами.
     * <p>
     * Вычисляет разницу (diff) между текущими закрепленными предметами и новым набором ID.
     * Удаляет преподавателя из старых курсов и добавляет в новые, минимизируя SQL-запросы.
     *
     * @param teacher    сущность преподавателя.
     * @param subjectIds целевой список ID предметов.
     */
    private void updateTeacherSubjectsInternal(User teacher, List<Long> subjectIds) {
        Set<Long> targetIds = subjectIds == null ? Collections.emptySet() : new HashSet<>(subjectIds);
        List<Subject> current = subjectRepository.findByTeachersContainingOrderByTitleAsc(teacher);
        List<Subject> subjectsToUpdate = new ArrayList<>();

        for (Subject s : current) {
            if (!targetIds.contains(s.getId())) {
                s.getTeachers().remove(teacher);
                subjectsToUpdate.add(s);
            }
        }

        if (!targetIds.isEmpty()) {
            subjectRepository.findAllById(targetIds).forEach(s -> {
                if (!s.getTeachers().contains(teacher)) {
                    s.getTeachers().add(teacher);
                    subjectsToUpdate.add(s);
                }
            });
        }

        if (!subjectsToUpdate.isEmpty()) {
            subjectRepository.saveAll(subjectsToUpdate);
            log.debug("Synchronized subject links for teacher. Updated {} subjects", subjectsToUpdate.size());
        }
    }
}
