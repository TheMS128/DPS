package com.project.dto.subjects;

import com.project.models.LabWork;
import com.project.models.Lecture;
import com.project.models.Test;
import com.project.models.enums.CourseItemType;

/**
 * Элемент раздела. Из полей {@code lecture}, {@code test} и {@code lab} заполнено одно, по виду элемента.
 *
 * @param id     идентификатор места в разделе, а не самой лекции или теста
 * @param hidden скрыт ли сам элемент; статус раздела здесь не учитывается
 */
public record CourseItemDto(Long id,
        CourseItemType type,
        String title,
        boolean hidden,
        Lecture lecture,
        Test test,
        LabWork lab) {
}
