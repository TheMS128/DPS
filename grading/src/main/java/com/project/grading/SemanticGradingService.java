package com.project.grading;

import com.project.grading.api.OpenAnswerGrade;
import com.project.grading.api.OpenAnswerGrader;
import com.project.grading.api.OpenAnswerGradingRequest;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.CosineSimilarity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Оценка открытого ответа по косинусному сходству эмбеддингов ответа студента и эталона.
 * <p>
 * Шкала кусочно-линейная: сходство не ниже {@code fullCreditThreshold} даёт полный балл,
 * ниже {@code zeroCreditThreshold} — ноль, между порогами балл растёт линейно.
 */
@Slf4j
@RequiredArgsConstructor
final class SemanticGradingService implements OpenAnswerGrader {

    private static final OpenAnswerGrade ZERO = new OpenAnswerGrade(0f);

    private final EmbeddingModel embeddingModel;
    private final SemanticGradingProperties properties;

    @Override
    public OpenAnswerGrade grade(OpenAnswerGradingRequest request) {
        if (isBlank(request.studentAnswer())) {
            return ZERO;
        }
        if (isBlank(request.referenceAnswer())) {
            log.warn("Reference answer is missing, open answer graded as 0");
            return ZERO;
        }

        try {
            double similarity = similarity(request.studentAnswer(), request.referenceAnswer());
            float points = toPoints(similarity, request.maxPoints());
            log.debug("Open answer graded: similarity={}, points={}/{}", similarity, points, request.maxPoints());
            return new OpenAnswerGrade(points);
        } catch (RuntimeException e) {
            // Сбой модели не должен ронять отправку теста; преподаватель может пересмотреть балл вручную.
            log.error("Semantic grading failed, open answer graded as 0", e);
            return ZERO;
        }
    }

    private double similarity(String studentAnswer, String referenceAnswer) {
        Embedding student = embeddingModel.embed(studentAnswer).content();
        Embedding reference = embeddingModel.embed(referenceAnswer).content();
        return CosineSimilarity.between(student, reference);
    }

    private float toPoints(double similarity, float maxPoints) {
        double full = properties.fullCreditThreshold();
        double zero = properties.zeroCreditThreshold();

        if (similarity >= full) {
            return maxPoints;
        }
        if (similarity < zero) {
            return 0f;
        }
        float ratio = (float) ((similarity - zero) / (full - zero));
        return Math.round(maxPoints * ratio * 10f) / 10f;
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
