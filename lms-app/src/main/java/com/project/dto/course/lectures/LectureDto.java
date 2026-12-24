package com.project.dto.course.lectures;

import com.project.models.enums.ContentStatus;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для создания и редактирования учебной лекции.
 * <p>
 * Поддерживает множественную загрузку файлов и управление
 * метаданными вложения.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class LectureDto {

    /**
     * Идентификатор лекции.
     */
    private Long id;

    /**
     * Идентификатор предмета, к которому относится лекция.
     */
    private Long subjectId;

    /**
     * Раздел для нового элемента; без него элемент попадёт в раздел по умолчанию.
     */
    private Long sectionId;

    /**
     * Заголовок лекционного занятия.
     */
    @NotBlank(message = "Название лекции обязательно")
    private String title;

    /**
     * Список новых файлов, выбранных для загрузки.
     */
    private List<MultipartFile> newFiles = new ArrayList<>();

    /**
     * Список уже существующих и сохраненных файлов лекции.
     */
    private List<LectureAttachmentDto> attachments = new ArrayList<>();

    /**
     * Статус публикации материала.
     */
    private ContentStatus status = ContentStatus.HIDDEN;

    /**
     * Вложенный DTO для описания прикрепленного файла лекции.
     * <p>
     * Хранит метаданные вложения, необходимые для корректного отображения
     * имени файла в интерфейсе и формирования путей для его загрузки.
     *
     * @author Anonymous
     * @version 1.0
     */
    @Data
    public static class LectureAttachmentDto {

        /**
         * Уникальный идентификатор файла в базе данных.
         */
        private Long id;

        /**
         * Исходное имя файла, которое было у пользователя при загрузке.
         */
        private String originalFileName;

        /**
         * Относительный путь к файлу в файловом хранилище сервера.
         */
        private String filePath;
    }
}
