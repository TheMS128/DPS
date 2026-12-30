package com.project.services.gradebook;

import com.project.models.enums.AssessmentType;

import java.util.List;

/**
 * Шкала итоговых оценок: перевод баллов в оценку и проходной балл.
 */
public final class GradeScale {

    /**
     * Наибольший итоговый балл. Баллы за дополнительные задания сверх него не учитываются.
     */
    public static final float MAX_SCORE = 100;

    private static final float PASS_SCORE = 60;
    private static final float GOOD_SCORE = 72;
    private static final float EXCELLENT_SCORE = 90;

    /**
     * Верхние границы интервалов шкалы. Каждая граница входит в свой интервал.
     */
    static final List<Integer> RANGE_ENDS = List.of((int) PASS_SCORE, (int) GOOD_SCORE, (int) EXCELLENT_SCORE, (int) MAX_SCORE);

    private GradeScale() {
    }

    /**
     * Для зачёта хватает ровно 60 баллов, для экзамена и дифференцированного зачёта нужно больше.
     */
    public static boolean isPassing(float score, AssessmentType type) {
        return type == AssessmentType.CREDIT ? score >= PASS_SCORE : score > PASS_SCORE;
    }

    public static String toText(float score, AssessmentType type) {
        boolean passing = isPassing(score, type);
        if (type == AssessmentType.CREDIT) {
            return passing ? "Зачтено" : "Не зачтено";
        }
        if (!passing) {
            return "2 (Неудовл.)";
        }
        if (score <= GOOD_SCORE) {
            return "3 (Удовл.)";
        }
        return score <= EXCELLENT_SCORE ? "4 (Хорошо)" : "5 (Отлично)";
    }
}
