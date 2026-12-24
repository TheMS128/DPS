package com.project.services.question;

/**
 * Начисление части баллов.
 */
final class Points {

    private Points() {
    }

    /**
     * Доля {@code part} из {@code total} от максимума, с точностью до 0,1 балла.
     */
    static float share(long part, long total, int maxPoints) {
        if (part <= 0 || total <= 0) {
            return 0f;
        }
        return Math.round(10f * maxPoints * part / total) / 10f;
    }

    /**
     * Полный балл, если верно всё; иначе доля верного или 0, если частичный балл выключен.
     */
    static float allOrShare(long right, long total, int maxPoints, boolean partialCredit) {
        if (right == total) {
            return maxPoints;
        }
        return partialCredit ? share(right, total, maxPoints) : 0f;
    }
}
