package com.project.services.admin;

import com.project.dto.admin.subject.CreateSubjectDto;
import com.project.dto.admin.subject.EditSubjectDto;
import com.project.dto.api.SubjectFormDto;
import com.project.dto.api.SubjectRecordDto;
import com.project.dto.api.SubjectRecordDto.AssignedGroupDto;
import com.project.dto.api.SubjectRecordDto.AssignedTeacherDto;
import com.project.models.Group;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
import com.project.models.enums.SubjectType;
import com.project.repositories.GroupRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import com.project.services.coursecontent.MaterialTitle;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Реестр предметов для мобильного приложения поверх сервиса веб-версии.
 */
@Service
@RequiredArgsConstructor
public class SubjectEditorService {

    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final AdminSubjectService subjectService;

    /**
     * @param search часть названия или описания; без неё возвращаются все предметы
     */
    @Transactional(readOnly = true)
    public List<SubjectRecordDto> find(@Nullable String search) {
        return subjectService.searchSubjects(search).stream()
                .sorted(Comparator.comparing(Subject::getTitle, String.CASE_INSENSITIVE_ORDER))
                .map(SubjectEditorService::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public SubjectRecordDto get(Long id) {
        return toDto(subjectRepository.findById(id).orElseThrow());
    }

    /**
     * Новый предмет скрыт от студентов.
     *
     * @return идентификатор созданного предмета
     * @throws IllegalArgumentException если форма заполнена неверно
     */
    @Transactional
    public Long create(SubjectFormDto form) {
        String title = check(form);

        CreateSubjectDto dto = new CreateSubjectDto();
        dto.setTitle(title);
        dto.setDescription(form.description());
        dto.setSubjectType(form.subjectType());
        dto.setAssessmentType(form.assessmentType());
        dto.setSelectedTeacherIds(form.teacherIds());
        dto.setSelectedGroupIds(form.groupIds());
        return subjectService.createSubject(dto);
    }

    /**
     * @throws IllegalArgumentException если форма заполнена неверно
     */
    @Transactional
    public void update(Long id, SubjectFormDto form) {
        Subject subject = subjectRepository.findById(id).orElseThrow();
        String title = check(form);
        subjectService.updateSubject(EditSubjectDto.builder()
                .id(id).title(title).description(form.description()).status(subject.getStatus())
                .subjectType(form.subjectType()).assessmentType(form.assessmentType())
                .selectedTeacherIds(form.teacherIds()).selectedGroupIds(form.groupIds()).build());
    }

    /**
     * Удаляет предмет с лекциями, тестами, работами и решениями.
     * Без транзакции: отказ базы приходит при её фиксации.
     *
     * @throws IllegalStateException если по предмету есть оценки или результаты тестов
     */
    public void delete(Long id) {
        subjectRepository.findById(id).orElseThrow();
        AdminSelection.delete(() -> subjectService.deleteSubject(id),
                "Удалить предмет нельзя: по нему есть оценки в ведомости или результаты тестов. Предмет можно скрыть.");
    }

    private String check(SubjectFormDto form) {
        String title = MaterialTitle.check(form.title(), "предмета");
        if (form.subjectType() == null || form.assessmentType() == null) {
            throw new IllegalArgumentException("Выберите тип дисциплины и форму аттестации.");
        }
        if (form.assessmentType() == AssessmentType.EXAM && form.subjectType() != SubjectType.STANDARD) {
            throw new IllegalArgumentException("Экзамен доступен только для стандартных дисциплин.");
        }
        AdminSelection.check(form.teacherIds(), ids -> userRepository.findAllById(ids).stream()
                .filter(user -> user.getRole() == Role.ROLE_TEACHER)
                .toList(), "преподавателей");
        AdminSelection.check(form.groupIds(), groupRepository::findAllById, "групп");
        return title;
    }

    private static SubjectRecordDto toDto(Subject subject) {
        return new SubjectRecordDto(subject.getId(), subject.getTitle(), subject.getDescription(),
                subject.getSubjectType(), subject.getAssessmentType(), subject.getStatus() == ContentStatus.PUBLISHED,
                subject.getTeachers().stream()
                        .sorted(Comparator.comparing(User::getFullName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                        .map(teacher -> new AssignedTeacherDto(teacher.getId(), teacher.getFullName()))
                        .toList(),
                subject.getEnrolledGroups().stream()
                        .sorted(Comparator.comparing(Group::getGroupName, String.CASE_INSENSITIVE_ORDER))
                        .map(group -> new AssignedGroupDto(group.getId(), group.getGroupName()))
                        .toList());
    }
}
