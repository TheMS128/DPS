package com.project.services.coursecontent;

import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.repositories.CourseItemRepository;
import com.project.repositories.GroupRepository;
import com.project.repositories.SubjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Единое правило, что видит студент: опубликованы предмет, раздел и сам элемент, а группа записана на предмет.
 * <p>
 * Администратору видно всё, преподавателю — всё в своих предметах, чужие ему закрыты.
 * Элемент, не лежащий ни в одном разделе, студенту не виден.
 */
@Service
@RequiredArgsConstructor
public class ContentVisibilityService {

    private final SubjectRepository subjectRepository;
    private final GroupRepository groupRepository;
    private final CourseItemRepository itemRepository;

    public boolean canViewSubject(User user, Subject subject) {
        return managesSubject(user, subject)
                || subject.getStatus() == ContentStatus.PUBLISHED
                && groupRepository.existsByStudentsContainingAndSubjectsContaining(user, subject);
    }

    /**
     * Доступен ли пользователю элемент курса, в том числе по прямой ссылке.
     *
     * @param status собственный статус элемента
     */
    public boolean canViewItem(User user, Subject subject, CourseItemType type, Long itemId, ContentStatus status) {
        return managesSubject(user, subject)
                || isPublished(type, itemId, status)
                && canViewSubject(user, subject);
    }

    /**
     * Опубликованы ли элемент и его раздел. Статус предмета и записанные группы не учитываются.
     */
    public boolean isPublished(CourseItemType type, Long itemId, ContentStatus status) {
        return status == ContentStatus.PUBLISHED
                && itemRepository.existsByTypeAndItemIdAndSectionStatus(type, itemId, ContentStatus.PUBLISHED);
    }

    private boolean managesSubject(User user, Subject subject) {
        return user.getRole() == Role.ROLE_ADMIN
                || user.getRole() == Role.ROLE_TEACHER
                && subjectRepository.existsByIdAndTeachersContaining(subject.getId(), user);
    }
}
