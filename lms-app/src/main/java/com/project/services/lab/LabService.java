package com.project.services.lab;

import com.project.dto.api.LabVersionDto;
import com.project.dto.course.labs.GradeLabDto;
import com.project.dto.course.labs.LabAttachmentDto;
import com.project.dto.course.labs.LabSubmissionDto;
import com.project.dto.course.labs.LabWorkDto;
import com.project.dto.subjects.FileDownloadDto;
import com.project.models.LabAttachment;
import com.project.models.LabSubmission;
import com.project.models.LabSubmissionFile;
import com.project.models.LabSubmissionVersion;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.repositories.LabAttachmentRepository;
import com.project.repositories.LabSubmissionFileRepository;
import com.project.repositories.LabSubmissionRepository;
import com.project.repositories.LabSubmissionVersionRepository;
import com.project.repositories.LabWorkRepository;
import com.project.repositories.SubjectRepository;
import com.project.repositories.UserRepository;
import com.project.services.coursecontent.ContentVisibilityService;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.CourseSectionService;
import com.project.services.UnsupportedFileTypeException;
import com.project.services.UploadPolicy;
import com.project.storage.FileNames;
import com.project.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

/**
 * Сервис для управления лабораторными и практическими работами курса.
 * <p>
 * Инкапсулирует бизнес-логику создания заданий, обработки загрузки решений
 * студентами (включая проверку дедлайнов) и выставления оценок преподавателями.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LabService {

    private final LabWorkRepository labWorkRepository;
    private final LabAttachmentRepository labAttachmentRepository;
    private final LabSubmissionRepository labSubmissionRepository;
    private final LabSubmissionVersionRepository versionRepository;
    private final LabSubmissionFileRepository submissionFileRepository;
    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final FileStorage fileStorage;
    private final CourseSectionService sectionService;
    private final ContentVisibilityService visibilityService;
    private final CourseDashboardService courseDashboardService;
    private final UploadPolicy uploadPolicy;

    /**
     * Проверяет, что лабораторная работа относится к предмету преподавателя.
     *
     * @param labId   идентификатор лабораторной работы.
     * @param email   email текущего пользователя.
     * @param isAdmin флаг роли администратора.
     * @return true, если доступ разрешен, иначе false.
     * @throws NoSuchElementException если лабораторная работа не найдена.
     */
    @Transactional(readOnly = true)
    public boolean hasAccessByLab(Long labId, String email, boolean isAdmin) {
        LabWork lab = labWorkRepository.findById(labId).orElseThrow();
        return courseDashboardService.hasAccessBySubject(lab.getSubject().getId(), email, isAdmin);
    }

    /**
     * Идентификатор лабораторной работы, к которой относится версия решения. Нужен для проверки прав.
     */
    @Transactional(readOnly = true)
    public Long getLabIdByVersion(Long versionId) {
        return versionRepository.findById(versionId).orElseThrow().getSubmission().getLabWork().getId();
    }

    /**
     * Идентификатор лабораторной работы, к которой прикреплён файл. Нужен для проверки прав.
     */
    @Transactional(readOnly = true)
    public Long getLabIdByAttachment(Long attachmentId) {
        return labAttachmentRepository.findById(attachmentId).orElseThrow().getLabWork().getId();
    }

    /**
     * Создает новую лабораторную работу и прикрепляет методические материалы.
     * <p>
     * Инициализирует сущность лабораторной работы с параметрами дедлайна и максимального балла,
     * после чего делегирует сохранение файлов вспомогательному приватному методу.
     *
     * @param dto объект передачи данных для создания лабораторной работы.
     * @throws IOException            при ошибках чтения загруженных файлов.
     * @throws NoSuchElementException если указанный учебный предмет не найден в базе данных.
     */
    @Transactional
    public void createLabWork(LabWorkDto dto) throws IOException {
        log.info("Initiating creation of new lab work '{}' for subject ID: {}", dto.getTitle(), dto.getSubjectId());
        Subject subject = subjectRepository.findById(dto.getSubjectId()).orElseThrow();

        LabWork labWork = LabWork.builder()
                .title(dto.getTitle())
                .description(dto.getDescription())
                .deadline(dto.getDeadline())
                .maxScore(dto.getMaxScore() != null ? dto.getMaxScore() : 100)
                .isMandatory(dto.getIsMandatory() != null ? dto.getIsMandatory() : true)
                .allowChangesAfterGrading(dto.isAllowChangesAfterGrading())
                .subject(subject)
                .build();

        handleAttachments(labWork, dto.getNewAttachments());
        labWorkRepository.save(labWork);
        sectionService.placeItem(subject, dto.getSectionId(), CourseItemType.LAB, labWork.getId());
        log.info("Successfully created lab work ID: {}", labWork.getId());
    }

    /**
     * Сохраняет присланные файлы новой версией решения. Прежние версии, их файлы и оценки остаются.
     *
     * @param labId идентификатор лабораторной работы.
     * @param files файлы решения, пустые пропускаются.
     * @param email адрес электронной почты студента.
     * @throws IOException                  при ошибках чтения загруженных файлов.
     * @throws NoSuchElementException       если студент или лабораторная работа не найдены.
     * @throws SecurityException            если работа студенту недоступна.
     * @throws IllegalArgumentException     если все файлы пустые; сообщение можно показать пользователю.
     * @throws IllegalStateException        если работа оценена и преподаватель не разрешил новые версии.
     * @throws UnsupportedFileTypeException если файл такого типа не принимается.
     */
    @Transactional
    public void submitLab(Long labId, List<MultipartFile> files, String email) throws IOException {
        // Блокировка студента: параллельные отправки получают номера версий по очереди.
        User student = userRepository.findByEmailForUpdate(email).orElseThrow();
        LabWork labWork = labWorkRepository.findById(labId).orElseThrow();
        if (!visibilityService.canViewItem(student, labWork.getSubject(), CourseItemType.LAB, labId, labWork.getStatus())) {
            log.warn("Access denied: User [{}] attempted to submit lab ID: {}", email, labId);
            throw new SecurityException("Лабораторная работа недоступна");
        }
        if (files.stream().allMatch(MultipartFile::isEmpty)) {
            throw new IllegalArgumentException("Прикрепите хотя бы один файл.");
        }
        uploadPolicy.check(files);

        LabSubmission submission = labSubmissionRepository.findByLabWorkIdAndStudentId(labId, student.getId())
                .orElseGet(() -> LabSubmission.builder().labWork(labWork).student(student).build());
        if (!labWork.acceptsNewVersion(submission)) {
            log.warn("User [{}] attempted to resubmit graded lab ID: {}", email, labId);
            throw new IllegalStateException("Работа уже оценена, отправить новую версию нельзя.");
        }

        LocalDateTime now = LocalDateTime.now();
        LabSubmissionVersion version = submission.addVersion(now,
                labWork.getDeadline() != null && now.isAfter(labWork.getDeadline()));
        for (MultipartFile file : files) {
            if (file.isEmpty()) {
                continue;
            }
            String originalName = FileNames.clean(file.getOriginalFilename());
            String key = fileStorage.store("labs/submissions", originalName, file.getInputStream(), file.getSize());
            version.getFiles().add(LabSubmissionFile.builder()
                    .filePath(key)
                    .originalFileName(originalName)
                    .version(version)
                    .build());
        }
        labSubmissionRepository.save(submission);
        log.info("Student [{}] submitted version {} of lab ID: {}, late: {}", email, version.getNumber(), labId, version.isLate());
    }

    /**
     * Выставляет оценку и комментарий версии решения.
     *
     * @param dto версия, оценка и комментарий преподавателя.
     * @throws IllegalArgumentException если балл вне допустимых границ или уже оценена более новая версия.
     * @throws NoSuchElementException   если версии нет.
     */
    @Transactional
    public void gradeLab(GradeLabDto dto) {
        LabSubmissionVersion version = versionRepository.findById(dto.getVersionId()).orElseThrow();
        LabSubmission submission = version.getSubmission();

        // Условие записано от обратного, чтобы не пропустить NaN.
        if (!(dto.getScore() >= 0 && dto.getScore() <= submission.getLabWork().getMaxScore())) {
            log.warn("Attempt to assign score {} outside of 0..{} for version ID: {}",
                    dto.getScore(), submission.getLabWork().getMaxScore(), dto.getVersionId());
            throw new IllegalArgumentException("Оценка должна быть от 0 до максимального балла за работу.");
        }
        if (submission.getVersions().stream()
                .anyMatch(other -> other.getNumber() > version.getNumber() && other.getScore() != null)) {
            throw new IllegalArgumentException("Уже оценена более новая версия решения.");
        }

        version.setScore(dto.getScore());
        version.setTeacherComment(dto.getTeacherComment());
        log.info("Graded version ID: {} with score: {}", dto.getVersionId(), dto.getScore());
    }

    /**
     * Возвращает решения студентов по лабораторной работе со всеми версиями.
     */
    @Transactional(readOnly = true)
    public List<LabSubmissionDto> getSubmissionsForLab(Long labId) {
        return labSubmissionRepository.findAllByLabWorkId(labId).stream()
                .map(submission -> {
                    User student = submission.getStudent();
                    return new LabSubmissionDto(student.getFullName(),
                            student.getGroup() != null ? student.getGroup().getGroupName() : "Без группы",
                            LabVersionDto.newestFirst(submission.getVersions()));
                })
                .toList();
    }

    /**
     * Подготавливает данные лабораторной работы для формы редактирования.
     * <p>
     * Извлекает метаданные работы и формирует список уже прикрепленных методических материалов
     * для вывода на веб-странице.
     *
     * @param labId идентификатор лабораторной работы.
     * @return заполненный объект LabWorkDto.
     * @throws NoSuchElementException если лабораторная работа не найдена.
     */
    @Transactional(readOnly = true)
    public LabWorkDto getLabWorkEditDto(Long labId) {
        log.debug("Fetching lab work data for editing form. Lab ID: {}", labId);
        LabWork lab = labWorkRepository.findById(labId).orElseThrow();

        LabWorkDto dto = new LabWorkDto();
        dto.setId(lab.getId());
        dto.setSubjectId(lab.getSubject().getId());
        dto.setTitle(lab.getTitle());
        dto.setDescription(lab.getDescription());
        dto.setDeadline(lab.getDeadline());
        dto.setMaxScore(lab.getMaxScore());
        dto.setIsMandatory(lab.getIsMandatory());
        dto.setAllowChangesAfterGrading(lab.isAllowChangesAfterGrading());

        dto.setExistingAttachments(lab.getAttachments().stream().map(att -> {
            LabAttachmentDto attDto = new LabAttachmentDto();
            attDto.setId(att.getId());
            attDto.setOriginalFileName(att.getOriginalFileName());
            attDto.setFilePath(att.getFilePath());
            return attDto;
        }).collect(Collectors.toList()));

        return dto;
    }

    /**
     * Обновляет параметры существующей лабораторной работы и загружает новые файлы.
     * <p>
     * Применяет изменения текстовых полей, дедлайна и ограничений баллов,
     * после чего обрабатывает загрузку дополнительных методических материалов.
     *
     * @param dto объект с обновленными данными лабораторной работы.
     * @return идентификатор учебного предмета для последующего перенаправления.
     * @throws IOException            при ошибках чтения загруженных файлов.
     * @throws NoSuchElementException если лабораторная работа не найдена.
     */
    @Transactional
    public Long updateLabWork(LabWorkDto dto) throws IOException {
        log.debug("Initiating update for lab work ID: {}", dto.getId());
        LabWork lab = labWorkRepository.findById(dto.getId()).orElseThrow();

        lab.setTitle(dto.getTitle());
        lab.setDescription(dto.getDescription());
        lab.setDeadline(dto.getDeadline());
        lab.setMaxScore(dto.getMaxScore());
        lab.setIsMandatory(dto.getIsMandatory() != null ? dto.getIsMandatory() : true);
        lab.setAllowChangesAfterGrading(dto.isAllowChangesAfterGrading());

        handleAttachments(lab, dto.getNewAttachments());

        labWorkRepository.save(lab);
        log.info("Lab work ID: {} successfully updated with new parameters", dto.getId());

        return lab.getSubject().getId();
    }

    /**
     * Удаляет лабораторную работу и все связанные с ней сданные решения.
     * <p>
     * Каскадно удаляет информацию из базы данных на основе идентификатора работы.
     *
     * @param labId идентификатор удаляемой лабораторной работы.
     * @return идентификатор родительского предмета для перенаправления.
     * @throws NoSuchElementException если лабораторная работа не найдена.
     */
    @Transactional
    public Long deleteLabWork(Long labId) {
        log.info("Initiating deletion process for lab work ID: {}", labId);
        LabWork lab = labWorkRepository.findById(labId).orElseThrow();
        Long subjectId = lab.getSubject().getId();

        lab.getAttachments().forEach(attachment -> fileStorage.delete(attachment.getFilePath()));
        lab.getSubmissions().stream()
                .flatMap(submission -> submission.getVersions().stream())
                .flatMap(version -> version.getFiles().stream())
                .forEach(file -> fileStorage.delete(file.getFilePath()));
        labWorkRepository.delete(lab);
        sectionService.removeItem(CourseItemType.LAB, labId);
        log.info("Lab work ID: {} and all associated submissions were permanently deleted", labId);

        return subjectId;
    }

    /**
     * Изменяет статус обязательности выполнения лабораторной работы.
     * <p>
     * Обновляет флаг, определяющий, требуется ли сдача данной работы для
     * получения итогового допуска или зачета по предмету.
     *
     * @param labId       идентификатор лабораторной работы.
     * @param isMandatory новый статус обязательности (true - обязательно).
     * @return идентификатор предмета для перенаправления.
     * @throws NoSuchElementException если лабораторная работа не найдена.
     */
    @Transactional
    public Long changeLabMandatoryStatus(Long labId, Boolean isMandatory) {
        LabWork lab = labWorkRepository.findById(labId).orElseThrow();
        lab.setIsMandatory(isMandatory != null ? isMandatory : true);
        labWorkRepository.save(lab);

        log.info("Mandatory status of lab work ID: {} successfully changed to {}", labId, isMandatory);
        return lab.getSubject().getId();
    }

    /**
     * Удаляет конкретный файл методического материала, прикрепленный к работе.
     * <p>
     * Извлекает запись о файле из БД, удаляет файл из хранилища
     * и после этого удаляет метаданные из базы.
     *
     * @param attachmentId идентификатор удаляемого вложения.
     * @throws NoSuchElementException если вложение не найдено.
     */
    @Transactional
    public void deleteAttachment(Long attachmentId) {
        log.info("Initiating deletion of lab attachment ID: {}", attachmentId);
        LabAttachment attachment = labAttachmentRepository.findById(attachmentId).orElseThrow();

        fileStorage.delete(attachment.getFilePath());
        labAttachmentRepository.delete(attachment);
        log.info("Attachment ID: {} metadata successfully deleted from database", attachmentId);
    }

    /**
     * Выполняет быстрое изменение максимального балла за лабораторную работу.
     * <p>
     * Применяется для оперативной корректировки ограничений оценки прямо из
     * таблицы управления курсом, минуя форму полного редактирования.
     *
     * @param labId    идентификатор лабораторной работы.
     * @param maxScore новое значение максимального балла.
     * @return идентификатор предмета для перенаправления.
     * @throws NoSuchElementException если лабораторная работа не найдена.
     */
    @Transactional
    public Long changeLabMaxScore(Long labId, Integer maxScore) {
        log.info("Initiating max score change to {} for lab work ID: {}", maxScore, labId);
        LabWork lab = labWorkRepository.findById(labId).orElseThrow();

        lab.setMaxScore(maxScore);
        labWorkRepository.save(lab);

        log.info("Max score of lab work ID: {} successfully changed to {}", labId, maxScore);
        return lab.getSubject().getId();
    }

    /**
     * Подготавливает файл решения к скачиванию: автору, преподавателю предмета или администратору.
     *
     * @param fileId  идентификатор файла в решении.
     * @param email   email текущего пользователя.
     * @param isAdmin флаг роли администратора.
     * @throws NoSuchElementException если файла нет.
     * @throws SecurityException      если решение чужое.
     */
    @Transactional(readOnly = true)
    public FileDownloadDto getSubmissionFile(Long fileId, String email, boolean isAdmin) {
        LabSubmissionFile file = submissionFileRepository.findById(fileId).orElseThrow();
        LabSubmission submission = file.getVersion().getSubmission();
        if (!submission.getStudent().getEmail().equals(email)
                && !courseDashboardService.hasAccessBySubject(submission.getLabWork().getSubject().getId(), email, isAdmin)) {
            throw new SecurityException("Доступ к решению запрещён");
        }
        return new FileDownloadDto(fileStorage.load(file.getFilePath()), file.getOriginalFileName());
    }

    /**
     * Публикует или скрывает лабораторную работу.
     *
     * @param labId  идентификатор лабораторной работы.
     * @param status новый статус.
     * @throws IllegalArgumentException если публикуется работа без описания и материалов; сообщение можно показать пользователю.
     */
    @Transactional
    public void changeLabStatus(Long labId, ContentStatus status) {
        LabWork lab = labWorkRepository.findById(labId).orElseThrow();
        boolean empty = (lab.getDescription() == null || lab.getDescription().isBlank()) && lab.getAttachments().isEmpty();
        if (status == ContentStatus.PUBLISHED && empty) {
            throw new IllegalArgumentException("Нельзя опубликовать работу без описания и материалов.");
        }
        lab.setStatus(status);
        log.info("Lab ID: {} status changed to {}", labId, status);
    }

    /**
     * Кладёт методические материалы в хранилище и привязывает их к лабораторной работе.
     */
    private void handleAttachments(LabWork labWork, List<MultipartFile> files) throws IOException {
        if (files == null || files.isEmpty()) {
            return;
        }
        uploadPolicy.check(files);

        for (MultipartFile file : files) {
            if (file.isEmpty()) {
                continue;
            }

            String originalName = FileNames.clean(file.getOriginalFilename());
            String key = fileStorage.store("labs/attachments", originalName, file.getInputStream(), file.getSize());

            labWork.getAttachments().add(LabAttachment.builder()
                    .filePath(key)
                    .originalFileName(originalName)
                    .labWork(labWork)
                    .build());
        }
    }
}
