package com.project.services.coursecontent;

import com.project.dto.course.lectures.LectureDto;
import com.project.models.Lecture;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.repositories.LectureRepository;
import com.project.repositories.SubjectRepository;
import com.project.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Сервис управления лекционными материалами курса.
 * <p>
 * Изолирует бизнес-логику создания лекций, работу с метаданными и
 * хранение прикреплённых файлов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseLectureService {

    private final LectureRepository lectureRepository;
    private final SubjectRepository subjectRepository;
    private final CourseDashboardService courseDashboardService;
    private final CourseSectionService sectionService;
    private final FileStorage fileStorage;

    /**
     * Проверяет права доступа к лекции через связанный предмет.
     * <p>
     * Делегирует проверку прав сервису дашборда на основе идентификатора предмета,
     * к которому прикреплена лекция.
     *
     * @param lectureId идентификатор лекции.
     * @param email     email текущего пользователя.
     * @param isAdmin   флаг роли администратора.
     * @return true, если доступ разрешен, иначе false.
     * @throws NoSuchElementException если лекция не найдена.
     */
    @Transactional(readOnly = true)
    public boolean hasAccessByLecture(Long lectureId, String email, boolean isAdmin) {
        log.debug("Verifying access rights for lecture ID: {}", lectureId);
        Lecture lecture = lectureRepository.findById(lectureId).orElseThrow();
        return courseDashboardService.hasAccessBySubject(lecture.getSubject().getId(), email, isAdmin);
    }

    /**
     * Кладёт файл в хранилище и привязывает его к лекции.
     */
    private void attachFile(Lecture lecture, MultipartFile file) throws IOException {
        String originalName = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
        String key = fileStorage.store("lectures", originalName, file.getInputStream(), file.getSize());
        lecture.getAttachments().add(LectureAttachment.builder()
                .filePath(key)
                .originalFileName(originalName)
                .lecture(lecture)
                .build());
    }

    /**
     * Регистрирует новую лекцию и сохраняет прикрепленные к ней файлы.
     * <p>
     * Создает метаданные лекции со статусом HIDDEN и итеративно сохраняет
     * каждый приложенный файл на диск и в БД.
     *
     * @param dto данные новой лекции из веб-формы.
     * @throws IOException            при ошибках записи файлов на диск.
     * @throws NoSuchElementException если предмет не найден.
     */
    @Transactional
    public void createLecture(LectureDto dto) throws IOException {
        log.debug("Initializing lecture creation for subject ID: {}", dto.getSubjectId());
        Subject subject = subjectRepository.findById(dto.getSubjectId()).orElseThrow();

        Lecture lecture = Lecture.builder()
                .title(dto.getTitle())
                .subject(subject)
                .dateAdded(LocalDateTime.now())
                .status(ContentStatus.HIDDEN)
                .attachments(new ArrayList<>())
                .build();

        if (dto.getNewFiles() != null && !dto.getNewFiles().isEmpty()) {
            for (MultipartFile file : dto.getNewFiles()) {
                if (!file.isEmpty()) {
                    attachFile(lecture, file);
                }
            }
        }

        lectureRepository.save(lecture);
        sectionService.placeItem(subject, dto.getSectionId(), CourseItemType.LECTURE, lecture.getId());
        log.info("New lecture '{}' created with {} files for subject ID: {}",
                dto.getTitle(), lecture.getAttachments().size(), dto.getSubjectId());
    }

    /**
     * Подготавливает данные лекции для отображения в форме редактирования.
     * <p>
     * Вытягивает метаданные лекции и мапит существующие файловые вложения в DTO.
     *
     * @param lectureId идентификатор лекции.
     * @return заполненный объект LectureDto.
     * @throws NoSuchElementException если лекция не найдена.
     */
    @Transactional(readOnly = true)
    public LectureDto getLectureEditDto(Long lectureId) {
        log.debug("Fetching lecture data for editing. Lecture ID: {}", lectureId);
        Lecture lecture = lectureRepository.findById(lectureId).orElseThrow();

        LectureDto dto = new LectureDto();
        dto.setId(lecture.getId());
        dto.setSubjectId(lecture.getSubject().getId());
        dto.setTitle(lecture.getTitle());
        dto.setStatus(lecture.getStatus());

        dto.setAttachments(lecture.getAttachments().stream().map(att -> {
            LectureDto.LectureAttachmentDto attDto = new LectureDto.LectureAttachmentDto();
            attDto.setId(att.getId());
            attDto.setOriginalFileName(att.getOriginalFileName());
            attDto.setFilePath(att.getFilePath());
            return attDto;
        }).collect(Collectors.toList()));

        return dto;
    }

    /**
     * Обновляет метаданные лекции и загружает новые файлы.
     * <p>
     * Обновляет заголовок и статус, а также добавляет новые прикрепленные файлы
     * к существующей коллекции вложений лекции.
     *
     * @param dto обновленные данные лекции.
     * @return идентификатор предмета для последующего редиректа.
     * @throws IOException            при ошибках записи новых файлов.
     * @throws NoSuchElementException если лекция не найдена.
     */
    @Transactional
    public Long updateLecture(LectureDto dto) throws IOException {
        log.debug("Updating lecture metadata for lecture ID: {}", dto.getId());
        Lecture lecture = lectureRepository.findById(dto.getId()).orElseThrow();

        lecture.setTitle(dto.getTitle());
        lecture.setStatus(dto.getStatus());

        if (dto.getNewFiles() != null && !dto.getNewFiles().isEmpty()) {
            for (MultipartFile file : dto.getNewFiles()) {
                if (!file.isEmpty()) {
                    attachFile(lecture, file);
                }
            }
            log.info("Successfully added new files to lecture ID: {}", dto.getId());
        }

        lectureRepository.save(lecture);
        log.info("Lecture ID: {} successfully updated", dto.getId());
        return lecture.getSubject().getId();
    }

    /**
     * Удаляет лекцию из базы данных и физически стирает прикрепленные файлы.
     * <p>
     * Выполняет итерацию по вложениям, удаляя их с диска, после чего
     * удаляет сущность лекции (что каскадно удаляет пути из БД).
     *
     * @param lectureId идентификатор удаляемой лекции.
     * @return идентификатор предмета для редиректа.
     * @throws NoSuchElementException если лекция не найдена.
     */
    @Transactional
    public Long deleteLecture(Long lectureId) {
        log.info("Initiating deletion process for lecture ID: {}", lectureId);
        Lecture lecture = lectureRepository.findById(lectureId).orElseThrow();
        Long subjectId = lecture.getSubject().getId();

        for (LectureAttachment att : lecture.getAttachments()) {
            fileStorage.delete(att.getFilePath());
        }
        lectureRepository.delete(lecture);
        sectionService.removeItem(CourseItemType.LECTURE, lectureId);

        log.info("Lecture ID: {} and all associated physical files were permanently deleted", lectureId);
        return subjectId;
    }

    /**
     * Удаляет один конкретный файл из лекции.
     * <p>
     * Находит файл в коллекции вложений лекции, удаляет его из хранилища
     * и отвязывает от сущности в базе данных.
     *
     * @param fileId    идентификатор вложения.
     * @param lectureId идентификатор лекции.
     * @throws NoSuchElementException если лекция не найдена.
     */
    @Transactional
    public void deleteLectureAttachment(Long fileId, Long lectureId) {
        log.info("Initiating deletion of attachment ID: {} from lecture ID: {}", fileId, lectureId);
        Lecture lecture = lectureRepository.findById(lectureId).orElseThrow();
        LectureAttachment attachmentToRemove = null;

        for (LectureAttachment att : lecture.getAttachments()) {
            if (att.getId().equals(fileId)) {
                attachmentToRemove = att;
                break;
            }
        }

        if (attachmentToRemove != null) {
            fileStorage.delete(attachmentToRemove.getFilePath());
            lecture.getAttachments().remove(attachmentToRemove);
            lectureRepository.save(lecture);
            log.info("Successfully deleted attachment ID: {} from lecture ID: {}", fileId, lectureId);
        } else {
            log.warn("Attachment ID: {} not found in lecture ID: {}", fileId, lectureId);
        }
    }

    /**
     * Изменяет статус видимости лекции (Черновик/Опубликована).
     * <p>
     *
     * @param lectureId идентификатор лекции.
     * @param status    новый целевой статус.
     * @return идентификатор предмета для редиректа.
     * @throws NoSuchElementException если лекция не найдена.
     */
    @Transactional
    public Long changeLectureStatus(Long lectureId, ContentStatus status) {
        Lecture lecture = lectureRepository.findById(lectureId).orElseThrow();
        lecture.setStatus(status);
        lectureRepository.save(lecture);

        log.info("Status of lecture ID: {} successfully changed to {}", lectureId, status);
        return lecture.getSubject().getId();
    }
}
