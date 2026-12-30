package com.project.dto.api;

import java.util.List;

/**
 * Кому открыт предмет: публикация и учебные группы.
 *
 * @param problems что мешает опубликовать предмет; у опубликованного список пуст
 * @param groups   все группы по названию, назначенные отмечены
 */
public record SubjectAccessDto(Long subjectId,
        String subjectTitle,
        boolean published,
        List<String> problems,
        List<SubjectGroupDto> groups) {

    public record SubjectGroupDto(Long id, String name, boolean enrolled) {
    }
}
