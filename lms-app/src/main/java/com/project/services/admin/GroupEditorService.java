package com.project.services.admin;

import com.project.dto.admin.group.CreateGroupDto;
import com.project.dto.admin.group.EditGroupDto;
import com.project.dto.api.GroupCardDto;
import com.project.dto.api.GroupDetailsDto;
import com.project.dto.api.GroupDetailsDto.GroupMemberDto;
import com.project.dto.api.GroupFormDto;
import com.project.models.Group;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.GroupRepository;
import com.project.repositories.UserRepository;
import com.project.services.coursecontent.MaterialTitle;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Учебные группы для мобильного приложения поверх сервиса веб-версии.
 */
@Service
@RequiredArgsConstructor
public class GroupEditorService {

    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final AdminGroupService groupService;

    /**
     * @param search часть названия; без неё возвращаются все группы
     */
    @Transactional(readOnly = true)
    public List<GroupCardDto> find(@Nullable String search) {
        return groupService.searchGroups(search).stream()
                .sorted(Comparator.comparing(Group::getGroupName, String.CASE_INSENSITIVE_ORDER))
                .map(group -> new GroupCardDto(group.getId(), group.getGroupName(), group.getStudents().size()))
                .toList();
    }

    @Transactional(readOnly = true)
    public GroupDetailsDto get(Long id) {
        Group group = groupRepository.findById(id).orElseThrow();
        return new GroupDetailsDto(id, group.getGroupName(), userRepository.findByGroupId(id).stream()
                .sorted(Comparator.comparing(User::getFullName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .map(student -> new GroupMemberDto(student.getId(), student.getFullName(), student.getEmail()))
                .toList());
    }

    /**
     * @return идентификатор созданной группы
     * @throws IllegalArgumentException если форма заполнена неверно
     * @throws IllegalStateException    если название занято
     */
    @Transactional
    public Long create(GroupFormDto form) {
        String name = MaterialTitle.check(form.name(), "группы");
        checkStudents(form);
        checkNameIsFree(name);

        CreateGroupDto dto = new CreateGroupDto();
        dto.setGroupName(name);
        dto.setSelectedStudentIds(form.studentIds());
        return groupService.createGroup(dto);
    }

    /**
     * @throws IllegalArgumentException если форма заполнена неверно
     * @throws IllegalStateException    если название занято
     */
    @Transactional
    public void update(Long id, GroupFormDto form) {
        Group group = groupRepository.findById(id).orElseThrow();
        String name = MaterialTitle.check(form.name(), "группы");
        checkStudents(form);
        if (!name.equals(group.getGroupName())) {
            checkNameIsFree(name);
        }
        groupService.updateGroup(EditGroupDto.builder()
                .id(id).groupName(name).selectedStudentIds(form.studentIds()).build());
    }

    /**
     * Студенты остаются без группы, предметы — без неё.
     */
    @Transactional
    public void delete(Long id) {
        groupRepository.findById(id).orElseThrow();
        groupService.deleteGroup(id);
    }

    private void checkStudents(GroupFormDto form) {
        AdminSelection.check(form.studentIds(), ids -> userRepository.findAllById(ids).stream()
                .filter(user -> user.getRole() == Role.ROLE_STUDENT)
                .toList(), "студентов");
    }

    private void checkNameIsFree(String name) {
        if (groupService.isGroupNameTaken(name)) {
            throw new IllegalStateException("Группа с таким названием уже существует.");
        }
    }
}
