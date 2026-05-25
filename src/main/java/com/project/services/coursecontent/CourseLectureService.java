package com.project.services.coursecontent;

import com.project.dto.course.lectures.LectureDto;
import com.project.models.Lecture;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.enums.ContentStatus;
import com.project.repositories.LectureRepository;
import com.project.repositories.SubjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Сервис управления лекционными материалами курса.
 * <p>
 * Изолирует бизнес-логику создания лекций, работу с метаданными и
 * безопасное управление физическими файлами на сервере.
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

    @Value("${upload.path:uploads}")
    private String uploadPath;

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
     * Безопасно сохраняет файл на диск с генерацией уникального имени.
     * <p>
     * Выполняет защиту от уязвимости Path Traversal, заменяя потенциально
     * опасные символы и генерируя безопасный UUID-префикс.
     *
     * @param file объект MultipartFile, полученный от клиента.
     * @return строковый массив, где [0] — путь для БД, [1] — оригинальное имя файла.
     * @throws IOException       при ошибках создания директорий или записи файла.
     * @throws SecurityException при обнаружении попытки выхода за пределы директории.
     */
    public String[] saveFileSafe(MultipartFile file) throws IOException {
        String originalName = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
        if (originalName.contains("..")) {
            log.error("Security alert! Malicious filename detected: {}", originalName);
            throw new SecurityException("Недопустимое имя файла.");
        }

        String safeFileName = Paths.get(originalName).getFileName().toString();
        String uniqueName = UUID.randomUUID() + "_" + safeFileName;

        Path targetPath = Paths.get(uploadPath, "lectures", uniqueName).toAbsolutePath().normalize();
        Files.createDirectories(targetPath.getParent());
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        log.info("File successfully uploaded and physical file saved as: {}", uniqueName);
        return new String[]{"/lectures/" + uniqueName, originalName};
    }

    /**
     * Удаляет файл лекции с физического носителя.
     * <p>
     * Безопасно разрешает путь и проверяет, находится ли удаляемый файл
     * в пределах разрешенной директории загрузок.
     *
     * @param path относительный путь к файлу из базы данных.
     */
    public void deleteFileSafe(String path) {
        try {
            if (path != null && !path.isBlank()) {
                String safePath = path.startsWith("/") ? path.substring(1) : path;
                Path target = Paths.get(uploadPath).resolve(safePath).toAbsolutePath().normalize();

                if (target.startsWith(Paths.get(uploadPath).toAbsolutePath().normalize())) {
                    if (Files.deleteIfExists(target)) {
                        log.info("Physical file successfully deleted from disk: {}", target);
                    }
                } else {
                    log.warn("Prevented attempt to delete file outside upload directory: {}", target);
                }
            }
        } catch (IOException e) {
            log.error("Failed to delete physical file on disk at path: {}. Error: {}", path, e.getMessage());
        }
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
                    String[] fileInfo = saveFileSafe(file);
                    LectureAttachment attachment = LectureAttachment.builder()
                            .filePath(fileInfo[0])
                            .originalFileName(fileInfo[1])
                            .lecture(lecture)
                            .build();
                    lecture.getAttachments().add(attachment);
                }
            }
        }

        lectureRepository.save(lecture);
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
                    String[] fileInfo = saveFileSafe(file);
                    LectureAttachment attachment = LectureAttachment.builder()
                            .filePath(fileInfo[0])
                            .originalFileName(fileInfo[1])
                            .lecture(lecture)
                            .build();
                    lecture.getAttachments().add(attachment);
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
            deleteFileSafe(att.getFilePath());
        }
        lectureRepository.delete(lecture);

        log.info("Lecture ID: {} and all associated physical files were permanently deleted", lectureId);
        return subjectId;
    }

    /**
     * Удаляет один конкретный файл из лекции.
     * <p>
     * Находит файл в коллекции вложений лекции, физически удаляет его с диска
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
            deleteFileSafe(attachmentToRemove.getFilePath());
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
