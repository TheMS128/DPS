package com.project.dto.api;

import com.project.dto.subjects.StudentGradeDto;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.SubjectType;
import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Страница курса: сведения о предмете и разделы с тем, что видно пользователю.
 *
 * @param grade успеваемость; только у студента
 */
public record CourseDto(Long id,
        String title,
        @Nullable String description,
        SubjectType subjectType,
        AssessmentType assessmentType,
        @Nullable StudentGradeDto grade,
        List<SectionDto> sections) {

    /**
     * Раздел курса.
     *
     * @param hidden скрыт ли раздел от студентов; студенту скрытые разделы не приходят
     */
    public record SectionDto(Long id, String title, boolean hidden, List<ItemDto> items) {
    }

    /**
     * Элемент раздела. Из полей {@code lecture}, {@code test} и {@code lab} заполнено одно, по виду элемента.
     *
     * @param id     идентификатор места в разделе, а не самой лекции или теста
     * @param hidden скрыт ли сам элемент; статус раздела здесь не учитывается
     */
    public record ItemDto(Long id,
            String title,
            boolean hidden,
            @Nullable LectureDto lecture,
            @Nullable TestDto test,
            @Nullable LabDto lab) {
    }

    public record LectureDto(Long id, @Nullable LocalDateTime dateAdded, List<FileDto> files) {
    }

    public record FileDto(Long id, String name) {
    }

    public record TestDto(Long id,
            boolean mandatory,
            @Nullable Integer timeLimitMinutes,
            @Nullable Integer maxAttempts,
            @Nullable LocalDateTime deadline) {
    }

    /**
     * Лабораторная работа.
     *
     * @param state состояние решения; только у студента
     * @param score оценка за решение, если оно проверено
     */
    public record LabDto(Long id,
            boolean mandatory,
            int maxScore,
            @Nullable LocalDateTime deadline,
            @Nullable SubmissionState state,
            @Nullable Float score) {
    }

    /**
     * Состояние решения студента.
     */
    public enum SubmissionState {

        NOT_SUBMITTED,

        ON_REVIEW,

        GRADED
    }
}
