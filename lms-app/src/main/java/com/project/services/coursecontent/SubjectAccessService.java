package com.project.services.coursecontent;

import com.project.dto.api.SubjectAccessDto;
import com.project.models.Subject;
import com.project.models.enums.ContentStatus;
import com.project.repositories.GroupRepository;
import com.project.repositories.SubjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

/**
 * Публикация предмета и его группы на одном экране приложения.
 * <p>
 * Права на предмет проверяет вызывающий код.
 */
@Service
@RequiredArgsConstructor
public class SubjectAccessService {

    private final SubjectRepository subjectRepository;
    private final GroupRepository groupRepository;
    private final CourseDashboardService dashboardService;

    /**
     * @throws NoSuchElementException если предмета нет
     */
    @Transactional(readOnly = true)
    public SubjectAccessDto getAccess(Long subjectId) {
        Subject subject = subjectRepository.findById(subjectId).orElseThrow();
        boolean published = subject.getStatus() == ContentStatus.PUBLISHED;
        return new SubjectAccessDto(subject.getId(), subject.getTitle(), published,
                published ? List.of() : dashboardService.validateSubjectForPublishing(subjectId),
                groupRepository.findAllByOrderByGroupNameAsc().stream()
                        .map(group -> new SubjectAccessDto.SubjectGroupDto(group.getId(), group.getGroupName(),
                                subject.getEnrolledGroups().contains(group)))
                        .toList());
    }

    /**
     * Публикует или скрывает предмет.
     *
     * @throws IllegalStateException  если предмет не готов к публикации; сообщение можно показать пользователю
     * @throws NoSuchElementException если предмета нет
     */
    @Transactional
    public void setPublished(Long subjectId, boolean published) {
        if (published) {
            List<String> problems = getAccess(subjectId).problems();
            if (!problems.isEmpty()) {
                throw new IllegalStateException("Нельзя опубликовать предмет. " + String.join(" ", problems));
            }
        }
        dashboardService.changeSubjectStatus(subjectId, published ? ContentStatus.PUBLISHED : ContentStatus.HIDDEN);
    }
}
