package com.project.grading;

import com.project.grading.api.OpenAnswerGrader;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Подключает ИИ-проверку к приложению: наружу публикуется только {@link OpenAnswerGrader}.
 */
@AutoConfiguration
@EnableConfigurationProperties(SemanticGradingProperties.class)
public class GradingAutoConfiguration {

    /** ONNX-модель грузится один раз при старте; тяжёлая, поэтому синглтон. */
    @Bean
    @ConditionalOnMissingBean
    EmbeddingModel gradingEmbeddingModel() {
        return new AllMiniLmL6V2EmbeddingModel();
    }

    @Bean
    @ConditionalOnMissingBean
    OpenAnswerGrader openAnswerGrader(EmbeddingModel embeddingModel, SemanticGradingProperties properties) {
        return new SemanticGradingService(embeddingModel, properties);
    }
}
