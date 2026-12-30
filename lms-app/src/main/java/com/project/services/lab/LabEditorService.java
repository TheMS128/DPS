package com.project.services.lab;

import com.project.dto.api.ApiTime;
import com.project.dto.api.FileDto;
import com.project.dto.api.LabFormDto;
import com.project.dto.api.LabSettingsDto;
import com.project.dto.course.labs.LabWorkDto;
import com.project.models.LabAttachment;
import com.project.models.LabWork;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.repositories.LabWorkRepository;
import com.project.services.coursecontent.CourseSectionService;
import com.project.services.coursecontent.MaterialTitle;
import com.project.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Настройки лабораторной для приложения. Форма сохраняется целиком: либо все изменения, либо ни одного.
 * <p>
 * Права на работу проверяет вызывающий код.
 */
@Service
@RequiredArgsConstructor
public class LabEditorService {

    private static final int MAX_SCORE = 1000;

    private final LabWorkRepository labRepository;
    private final LabService labService;
    private final CourseSectionService sectionService;
    private final FileStorage fileStorage;

    /**
     * @throws NoSuchElementException если работы нет
     */
    @Transactional(readOnly = true)
    public LabSettingsDto getSettings(Long labId) {
        LabWork lab = labRepository.findById(labId).orElseThrow();
        return new LabSettingsDto(lab.getId(), lab.getSubject().getId(),
                sectionService.getSectionId(CourseItemType.LAB, labId),
                lab.getTitle(), lab.getDescription(), ApiTime.toInstant(lab.getDeadline()), lab.getMaxScore(),
                lab.getIsMandatory(), lab.isAllowChangesAfterGrading(), lab.getStatus() == ContentStatus.PUBLISHED,
                lab.getAttachments().stream()
                        .map(file -> new FileDto(file.getId(), file.getOriginalFileName()))
                        .toList());
    }

    /**
     * Создаёт работу. Если в ней есть описание или материалы, её можно сразу опубликовать.
     *
     * @return идентификатор новой работы
     * @throws IllegalArgumentException если форма заполнена неверно; сообщение можно показать пользователю
     */
    @Transactional
    public Long create(Long subjectId, LabFormDto form) throws IOException {
        LabWorkDto dto = toDto(form);
        dto.setSubjectId(subjectId);
        dto.setSectionId(form.sectionId());
        Long labId = labService.createLabWork(dto);
        labService.changeLabStatus(labId, toStatus(form));
        return labId;
    }

    /**
     * Сохраняет поля, раздел, публикацию, новые и удалённые материалы.
     *
     * @throws IllegalArgumentException если форма заполнена неверно; сообщение можно показать пользователю
     * @throws NoSuchElementException   если нет работы, раздела или удаляемого файла
     */
    @Transactional
    public void update(Long labId, LabFormDto form) throws IOException {
        LabWorkDto dto = toDto(form);
        dto.setId(labId);
        LabWork lab = labRepository.findById(labId).orElseThrow();
        checkGivenScores(lab, dto.getMaxScore());

        List<Long> removedIds = form.removedFileIds() == null ? List.of() : form.removedFileIds();
        List<LabAttachment> removed = lab.getAttachments().stream()
                .filter(file -> removedIds.contains(file.getId()))
                .toList();
        if (removed.size() != removedIds.stream().distinct().count()) {
            throw new NoSuchElementException("Some files do not belong to lab ID " + labId);
        }
        if (form.sectionId() != null) {
            sectionService.changeSection(CourseItemType.LAB, labId, form.sectionId());
        }
        labService.updateLabWork(dto);
        lab.getAttachments().removeAll(removed);
        labService.changeLabStatus(labId, toStatus(form));
        // Удаление из хранилища не откатывается, поэтому оно последнее, когда все проверки пройдены.
        removed.forEach(file -> fileStorage.delete(file.getFilePath()));
    }

    /**
     * Удаляет работу с материалами.
     *
     * @throws IllegalStateException  если студенты уже отправляли решения: вместе с работой пропали бы файлы и оценки
     * @throws NoSuchElementException если работы нет
     */
    @Transactional
    public void delete(Long labId) {
        if (!labRepository.findById(labId).orElseThrow().getSubmissions().isEmpty()) {
            throw new IllegalStateException("Удалить работу нельзя: студенты уже отправляли решения. Работу можно скрыть.");
        }
        labService.deleteLabWork(labId);
    }

    private static LabWorkDto toDto(LabFormDto form) {
        if (form.maxScore() == null || form.maxScore() < 1 || form.maxScore() > MAX_SCORE) {
            throw new IllegalArgumentException("Наибольший балл должен быть от 1 до " + MAX_SCORE + ".");
        }
        LabWorkDto dto = new LabWorkDto();
        dto.setTitle(MaterialTitle.check(form.title(), "работы"));
        dto.setDescription(form.description() == null || form.description().isBlank() ? null : form.description());
        dto.setDeadline(ApiTime.toLocal(form.deadline()));
        dto.setMaxScore(form.maxScore());
        dto.setIsMandatory(form.mandatory());
        dto.setAllowChangesAfterGrading(form.allowChangesAfterGrading());
        dto.setNewAttachments(form.files() == null ? List.of() : form.files());
        return dto;
    }

    private static void checkGivenScores(LabWork lab, int maxScore) {
        if (lab.getSubmissions().stream()
                .flatMap(submission -> submission.getVersions().stream())
                .anyMatch(version -> version.getScore() != null && version.getScore() > maxScore)) {
            throw new IllegalArgumentException("Наибольший балл не может быть меньше уже выставленных оценок.");
        }
    }

    private static ContentStatus toStatus(LabFormDto form) {
        return form.published() ? ContentStatus.PUBLISHED : ContentStatus.HIDDEN;
    }
}
