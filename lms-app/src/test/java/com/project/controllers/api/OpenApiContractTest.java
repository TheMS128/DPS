package com.project.controllers.api;

import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.JsonSchema;
import io.swagger.v3.oas.models.media.Schema;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Сверяет {@code frontend/openapi.json} с контроллерами {@code /api}. По этому файлу собираются типы TypeScript.
 * <p>
 * После изменения API файл обновляет команда {@code ./gradlew :lms-app:test --tests *OpenApiContractTest -PupdateOpenApi}.
 */
@SpringBootTest(properties = {
        "springdoc.paths-to-match=/api/**",
        "springdoc.writer-with-order-by-keys=true",
        "springdoc.writer-with-default-pretty-printer=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiContractTest {

    private static final Path CONTRACT = Path.of("frontend/openapi.json");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contractMatchesControllers() throws Exception {
        String actual = mockMvc.perform(get("/v3/api-docs").with(user("api"))).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n") + "\n";

        if (Boolean.getBoolean("openapi.update")) {
            Files.writeString(CONTRACT, actual);
        }
        assertThat(actual).contains("\"/api/subjects\"")
                .as("API изменился, обновите frontend/openapi.json (команда — в описании теста)")
                .isEqualTo(Files.readString(CONTRACT).replace("\r\n", "\n"));
    }

    /**
     * Все поля ответа обязательны, а помеченные {@link Nullable} могут прийти равными null: так их и пишет Jackson.
     * Сам springdoc считает необязательным каждое поле.
     */
    @TestConfiguration
    static class RecordNullability {

        static {
            SpringDocUtils.getConfig().addRequestWrapperToIgnore(CsrfToken.class);
        }

        @Bean
        ModelConverter recordNullability() {
            return (type, context, chain) -> {
                Schema<?> resolved = chain.hasNext() ? chain.next().resolve(type, context, chain) : null;
                Class<?> record = Json.mapper().constructType(type.getType()).getRawClass();
                Schema<?> schema = context.getDefinedModels().get(record.getSimpleName());
                if (record.isRecord() && schema != null) {
                    schema.setRequired(List.copyOf(schema.getProperties().keySet()));
                    for (RecordComponent component : record.getRecordComponents()) {
                        if (component.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                            schema.getProperties().compute(component.getName(), (_, property) -> orNull(property));
                        }
                    }
                }
                return resolved;
            };
        }

        /**
         * К простому типу null добавляется прямо, а ссылка на другую запись становится выбором из двух.
         */
        private static Schema<?> orNull(Schema<?> property) {
            Schema<Object> nullable = new JsonSchema();
            nullable.addType("null");
            if (property.get$ref() != null) {
                return new JsonSchema().anyOf(List.of(property, nullable));
            }
            if (property.getAnyOf() == null) {
                property.setTypes(new TreeSet<>(property.getTypes()));
                property.getTypes().add("null");
            }
            return property;
        }

        @Bean
        OpenApiCustomizer withoutServers() {
            return api -> api.setServers(null);
        }
    }
}
