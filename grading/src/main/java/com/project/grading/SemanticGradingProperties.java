package com.project.grading;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Пороги шкалы семантической оценки ({@code lms.grading.semantic.*}).
 *
 * @param fullCreditThreshold сходство, начиная с которого ставится полный балл
 * @param zeroCreditThreshold сходство, ниже которого ставится 0
 */
@ConfigurationProperties("lms.grading.semantic")
record SemanticGradingProperties(
        @DefaultValue("0.85") double fullCreditThreshold,
        @DefaultValue("0.70") double zeroCreditThreshold) {

    SemanticGradingProperties {
        if (zeroCreditThreshold >= fullCreditThreshold) {
            throw new IllegalArgumentException(
                    "zeroCreditThreshold must be less than fullCreditThreshold: %s >= %s"
                            .formatted(zeroCreditThreshold, fullCreditThreshold));
        }
    }
}
