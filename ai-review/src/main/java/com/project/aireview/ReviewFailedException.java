package com.project.aireview;

/**
 * Черновик по этой работе не получился. Сообщение увидит преподаватель.
 */
public class ReviewFailedException extends RuntimeException {

    private final boolean permanent;

    private ReviewFailedException(String message, boolean permanent) {
        super(message);
        this.permanent = permanent;
    }

    /**
     * Повтор не поможет: дело в самой работе.
     */
    public static ReviewFailedException permanent(String message) {
        return new ReviewFailedException(message, true);
    }

    /**
     * Модель ответила негодно, в другой раз может ответить лучше.
     */
    public static ReviewFailedException retryable(String message) {
        return new ReviewFailedException(message, false);
    }

    public boolean isPermanent() {
        return permanent;
    }
}
