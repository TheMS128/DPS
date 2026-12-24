package com.project.dto.subjects;

import com.project.models.Subject;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO для передачи агрегированных данных о предмете на страницу деталей курса.
 * <p>
 * Инкапсулирует базовую информацию о курсе и его разделы, отфильтрованные
 * с учетом прав доступа пользователя.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubjectDetailsDto {

    /**
     * Сущность предмета с метаданными.
     */
    private Subject subject;

    /**
     * Разделы с содержимым (все для преподавателя, только видимые для студента).
     */
    private List<CourseSectionDto> sections;

    /**
     * Флаг, указывающий, является ли запрашивающий пользователь студентом.
     */
    private boolean isStudent;
}
