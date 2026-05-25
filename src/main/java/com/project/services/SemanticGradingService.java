package com.project.services;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2q.AllMiniLmL6V2QuantizedEmbeddingModel;
import dev.langchain4j.store.embedding.CosineSimilarity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Сервис для автоматической проверки открытых ответов с использованием семантического анализа (ИИ).
 * <p>
 * Работает локально (In-Process ONNX), превращая текст в многомерные векторы (эмбеддинги)
 * и вычисляя их косинусное сходство. Является автономным инфраструктурным компонентом,
 * не зависящим от внешних API и баз данных.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
public class SemanticGradingService {

    private final EmbeddingModel embeddingModel = new AllMiniLmL6V2QuantizedEmbeddingModel();

    /**
     * Сравнивает смысл ответа студента с эталоном преподавателя и вычисляет итоговый балл.
     * <p>
     * Выполняет векторизацию обоих текстов и рассчитывает их косинусное сходство.
     * Оценка выставляется на основе нелинейной шкалы: сходство &gt;= 0.85 дает полный балл,
     * сходство от 0.70 до 0.85 рассчитывается пропорционально, ниже 0.70 — 0 баллов.
     *
     * @param studentAnswer   текст ответа, предоставленный студентом.
     * @param referenceAnswer эталонный текст ответа, заданный преподавателем.
     * @param maxPoints       максимально возможное количество баллов за данный вопрос.
     * @return вычисленный балл (от 0 до maxPoints), округленный до десятых.
     */
    public float gradeOpenQuestion(String studentAnswer, String referenceAnswer, float maxPoints) {
        if (studentAnswer == null || studentAnswer.trim().isEmpty()) {
            log.debug("Student answer is null or empty. Assigning 0 points");
            return 0f;
        }

        if (referenceAnswer == null || referenceAnswer.trim().isEmpty()) {
            log.warn("Reference answer is missing. Cannot perform semantic grading");
            return 0f;
        }

        try {
            log.debug("Initiating semantic analysis for student answer");

            Embedding studentVector = embeddingModel.embed(studentAnswer).content();
            Embedding referenceVector = embeddingModel.embed(referenceAnswer).content();

            double similarity = CosineSimilarity.between(studentVector, referenceVector);
            log.debug("Semantic similarity calculated: {}", similarity);

            float awardedPoints;
            if (similarity >= 0.85) {
                awardedPoints = maxPoints;
            } else if (similarity >= 0.70) {
                float partialRatio = (float) ((similarity - 0.70) / (0.85 - 0.70));
                awardedPoints = Math.round((maxPoints * partialRatio) * 10.0f) / 10.0f;
            } else {
                awardedPoints = 0f;
            }

            log.info("Successfully graded open question. Similarity: {}, Awarded points: {}/{}",
                    similarity, awardedPoints, maxPoints);

            return awardedPoints;

        } catch (Exception e) {
            log.error("AI Grading failed. Error computing semantic similarity: {}", e.getMessage(), e);
            return 0f;
        }
    }
}
