package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Из кого можно выбрать участников отчёта: группы по названию, люди по ФИО.
 */
public record ReportOptionsDto(List<ReportGroupDto> groups, List<ReportPersonDto> students, List<ReportPersonDto> teachers) {

    public record ReportGroupDto(Long id, String name) {
    }

    /**
     * @param email отличает однофамильцев
     * @param group учебная группа, есть только у студента
     */
    public record ReportPersonDto(String id, String name, String email, @Nullable String group) {
    }
}
