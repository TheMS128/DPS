package com.project.dto.subjects;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.core.io.Resource;

/**
 * DTO для передачи данных файла лекции контроллеру для последующего скачивания.
 * <p>
 * Содержит бинарный поток данных файла и его оригинальное название, необходимое
 * для формирования корректных HTTP-заголовков (Content-Disposition).
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LectureDownloadDto {

    /**
     * Поток данных запрошенного файла.
     */
    private Resource resource;

    /**
     * Оригинальное название файла вместе с расширением.
     */
    private String originalFileName;
}
