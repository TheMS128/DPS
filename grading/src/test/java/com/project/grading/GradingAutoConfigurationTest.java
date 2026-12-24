package com.project.grading;

import com.project.grading.api.OpenAnswerGrader;
import com.project.grading.api.OpenAnswerGradingRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class GradingAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(GradingAutoConfiguration.class));

    @Test
    void identicalAnswerGetsFullPoints() {
        contextRunner.run(context -> {
            OpenAnswerGrader grader = context.getBean(OpenAnswerGrader.class);
            String answer = "Garbage collector frees memory of unreachable objects";

            float points = grader.grade(new OpenAnswerGradingRequest(answer, answer, 5f)).awardedPoints();

            assertThat(points).isEqualTo(5f);
        });
    }

    @Test
    void blankAnswerGetsZero() {
        contextRunner.run(context -> {
            OpenAnswerGrader grader = context.getBean(OpenAnswerGrader.class);

            float points = grader.grade(new OpenAnswerGradingRequest("  ", "reference", 5f)).awardedPoints();

            assertThat(points).isZero();
        });
    }

    @Test
    void invalidThresholdsFailStartup() {
        contextRunner
                .withPropertyValues(
                        "lms.grading.semantic.full-credit-threshold=0.5",
                        "lms.grading.semantic.zero-credit-threshold=0.6")
                .run(context -> assertThat(context).hasFailed());
    }
}
