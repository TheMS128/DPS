package com.project.aireview.draft;

import java.util.List;

/**
 * Ответ второго прохода: решение по каждому замечанию первого.
 */
record SelfcheckAnswer(List<Decision> decisions) {

    SelfcheckAnswer {
        decisions = ReviewAnswer.orEmpty(decisions);
    }

    /**
     * @param index номер замечания, начиная с нуля
     */
    record Decision(int index, String decision, String severity, String reason) {
    }
}
