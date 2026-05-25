package com.project.dto.subjects;

import com.project.models.Group;
import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO для настройки прав доступа академических групп к предмету.
 * <p>
 * Используется в интерфейсе управления курсом для массового
 * назначения или отзыва доступа у студенческих групп.
 *
 * @author Anonymous
 * @version 1.0
 */
@Data
public class ConfigureGroupsDto {

    /**
     * Идентификатор настраиваемого предмета.
     */
    private Long subjectId;

    /**
     * Название предмета для отображения в заголовке формы.
     */
    private String subjectTitle;

    /**
     * Полный список всех существующих групп в системе.
     */
    private List<Group> allGroups = new ArrayList<>();

    /**
     * Список идентификаторов групп, которым разрешен доступ.
     */
    private List<Long> selectedGroupIds = new ArrayList<>();
}
