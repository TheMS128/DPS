package com.project.dto.api;

import com.project.models.LabSubmissionVersion;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Версия решения лабораторной работы.
 *
 * @param late  отправлена ли после срока
 * @param score оценка этой версии; {@code null}, пока её не проверили
 */
public record LabVersionDto(Long id,
        int number,
        Instant submissionTime,
        boolean late,
        @Nullable Float score,
        @Nullable String teacherComment,
        List<FileDto> files) {

    /**
     * Версии решения, начиная с последней.
     */
    public static List<LabVersionDto> newestFirst(List<LabSubmissionVersion> versions) {
        return versions.reversed().stream().map(LabVersionDto::of).toList();
    }

    private static LabVersionDto of(LabSubmissionVersion version) {
        return new LabVersionDto(version.getId(), version.getNumber(), ApiTime.toInstant(version.getSubmissionTime()), version.isLate(),
                version.getScore(), version.getTeacherComment(), version.getFiles().stream()
                        .map(file -> new FileDto(file.getId(), file.getOriginalFileName()))
                        .toList());
    }
}
