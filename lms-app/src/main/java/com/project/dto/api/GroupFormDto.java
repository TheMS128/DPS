package com.project.dto.api;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Учебная группа в форме администратора.
 *
 * @param studentIds полный состав: не указанные студенты выходят из группы, указанные переходят из своих прежних групп
 */
public record GroupFormDto(@Nullable String name, List<String> studentIds) {
}
