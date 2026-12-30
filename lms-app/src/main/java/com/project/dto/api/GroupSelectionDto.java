package com.project.dto.api;

import java.util.List;

/**
 * Полный список групп предмета: группы, которых в нём нет, теряют доступ.
 */
public record GroupSelectionDto(List<Long> groupIds) {
}
