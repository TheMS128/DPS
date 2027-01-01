package com.project.dto.api;

import com.project.models.enums.AssessmentType;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Ведомость предмета: студенты назначенных групп, по группам и ФИО.
 */
public record GradebookDto(Long subjectId,
        String subjectTitle,
        AssessmentType assessmentType,
        List<GradebookEntryDto> students) {

    /**
     * @param calculatedScore сумма баллов за работы и тесты, а у утверждённой оценки — сумма на день утверждения
     * @param manualScore     балл, который преподаватель поставил вместо суммы
     * @param comment         причина корректировки
     * @param grade           оценка по шкале предмета; пока {@code signed} не установлен — предварительная
     * @param passing         хватает ли балла для утверждения
     * @param missingWorks    обязательные работы и тесты, без которых рассчитанный балл не утвердить
     */
    public record GradebookEntryDto(String studentId,
            String studentName,
            String groupName,
            float calculatedScore,
            @Nullable Float manualScore,
            @Nullable String comment,
            String grade,
            boolean passing,
            List<String> missingWorks,
            boolean signed) {
    }
}
