package com.project.services.gradebook;

import com.project.models.enums.AssessmentType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Границы шкалы оценок.
 */
class GradeScaleTest {

    @ParameterizedTest
    @CsvSource({
            "CREDIT, 59.9, Не зачтено, false", "CREDIT, 60, Зачтено, true",
            "EXAM, 60, 2 (Неудовл.), false", "EXAM, 60.1, 3 (Удовл.), true", "EXAM, 72, 3 (Удовл.), true",
            "EXAM, 72.1, 4 (Хорошо), true", "EXAM, 90, 4 (Хорошо), true", "EXAM, 90.1, 5 (Отлично), true",
            "DIFF_CREDIT, 60, 2 (Неудовл.), false", "DIFF_CREDIT, 100, 5 (Отлично), true"})
    void scoreBecomesGrade(AssessmentType type, float score, String text, boolean passing) {
        assertThat(GradeScale.toText(score, type)).isEqualTo(text);
        assertThat(GradeScale.isPassing(score, type)).isEqualTo(passing);
    }
}
