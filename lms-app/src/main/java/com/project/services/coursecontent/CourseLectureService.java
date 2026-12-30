package com.project.services.coursecontent;

import com.project.dto.api.FileDto;
import com.project.dto.api.LectureEditDto;
import com.project.dto.api.LectureFormDto;
import com.project.dto.course.lectures.LectureDto;
import com.project.models.Lecture;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.repositories.LectureRepository;
import com.project.repositories.SubjectRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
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

    private static final int MAX_TITLE_LENGTH = 255;

    private final LectureRepository lectureRepository;
    private final SubjectRepository subjectRepository;
    private final CourseDashboardService courseDashboardService;
    private final CourseSectionService sectionService;
    private final FileStorage fileStorage;
    private final UploadPolicy uploadPolicy;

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
        String originalName = FileNames.clean(file.getOriginalFilename());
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
     * @return идентификатор новой лекции.
     * @throws IOException            при ошибках записи файлов на диск.
     * @throws NoSuchElementException если предмет не найден.
     */
    @Transactional
    public Long createLecture(LectureDto dto) throws IOException {
        uploadPolicy.check(dto.getNewFiles());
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
        return lecture.getId();
    }

    /**
     * Лекция для формы приложения.
     *
     * @throws NoSuchElementException если лекция не найдена.
     */
    @Transactional(readOnly = true)
    public LectureEditDto getLecture(Long lectureId) {
        Lecture lecture = lectureRepository.findById(lectureId).orElseThrow();
        return new LectureEditDto(lecture.getId(), lecture.getSubject().getId(),
                sectionService.getSectionId(CourseItemType.LECTURE, lectureId),
                lecture.getTitle(), lecture.getStatus() == ContentStatus.PUBLISHED,
                lecture.getAttachments().stream()
                        .map(file -> new FileDto(file.getId(), file.getOriginalFileName()))
                        .toList());
    }

    /**
     * Создаёт лекцию из формы приложения. В отличие от веб-формы её можно сразу опубликовать.
     *
     * @return идентификатор новой лекции.
     * @throws IllegalArgumentException если название не подходит или нет файлов; сообщение можно показать пользователю.
     */
    @Transactional
    public Long createLecture(Long subjectId, LectureFormDto form) throws IOException {
        LectureDto dto = toDto(form);
        if (dto.getNewFiles().stream().allMatch(MultipartFile::isEmpty)) {
            throw new IllegalArgumentException("Прикрепите хотя бы один файл.");
        }
        dto.setSubjectId(subjectId);
        dto.setSectionId(form.sectionId());
        Long lectureId = createLecture(dto);
        changeLectureStatus(lectureId, dto.getStatus());
        return lectureId;
    }

    /**
     * Сохраняет форму приложения целиком: поля, раздел, новые и удалённые файлы.
     *
     * @throws IllegalArgumentException если название не подходит; сообщение можно показать пользователю.
     * @throws NoSuchElementException   если нет лекции, раздела или удаляемого файла.
     */
    @Transactional
    public void updateLecture(Long lectureId, LectureFormDto form) throws IOException {
        LectureDto dto = toDto(form);
        dto.setId(lectureId);
        List<Long> removed = form.removedFileIds() == null ? List.of() : form.removedFileIds().stream().distinct().toList();
        // Удаление из хранилища не откатывается, поэтому сначала проверяется весь список.
        if (!getLecture(lectureId).files().stream().map(FileDto::id).toList().containsAll(removed)) {
            throw new NoSuchElementException("Some files do not belong to lecture ID " + lectureId);
        }
        if (form.sectionId() != null) {
            sectionService.changeSection(CourseItemType.LECTURE, lectureId, form.sectionId());
        }
        updateLecture(dto);
        for (Long fileId : removed) {
            deleteLectureAttachment(fileId, lectureId);
        }
    }

    private static LectureDto toDto(LectureFormDto form) {
        String title = form.title() == null ? "" : form.title().strip();
        if (title.isEmpty()) {
            throw new IllegalArgumentException("Введите название лекции.");
        }
        if (title.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Название лекции должно быть не длиннее " + MAX_TITLE_LENGTH + " символов.");
        }
        LectureDto dto = new LectureDto();
        dto.setTitle(title);
        dto.setStatus(form.published() ? ContentStatus.PUBLISHED : ContentStatus.HIDDEN);
        dto.setNewFiles(form.files() == null ? List.of() : form.files());
        return dto;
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
        uploadPolicy.check(dto.getNewFiles());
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
     * @throws NoSuchElementException если лекция не найдена или файл прикреплён не к ней.
     */
    @Transactional
    public void deleteLectureAttachment(Long fileId, Long lectureId) {
        log.info("Initiating deletion of attachment ID: {} from lecture ID: {}", fileId, lectureId);
        Lecture lecture = lectureRepository.findById(lectureId).orElseThrow();
        LectureAttachment attachment = lecture.getAttachments().stream()
                .filter(att -> att.getId().equals(fileId))
                .findFirst().orElseThrow();

        fileStorage.delete(attachment.getFilePath());
        lecture.getAttachments().remove(attachment);
        log.info("Successfully deleted attachment ID: {} from lecture ID: {}", fileId, lectureId);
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
