package com.project.dto.subjects;

import com.project.models.Lecture;
import com.project.models.Subject;
import com.project.models.Test;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO для передачи агрегированных данных о предмете на страницу деталей курса.
 * <p>
 * Инкапсулирует базовую информацию о курсе, а также предварительно отфильтрованные
 * списки лекций и тестов (с учетом прав доступа пользователя).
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
     * Список лекций (все для преподавателя, только опубликованные для студента).
     */
    private List<Lecture> lectures;

    /**
     * Список тестов (все для преподавателя, только опубликованные для студента).
     */
    private List<Test> tests;

    /**
     * Флаг, указывающий, является ли запрашивающий пользователь студентом.
     */
    private boolean isStudent;
}
