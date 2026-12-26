package com.project.configs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Режим нагрузочного теста стирает данные: он не открывает доступ в других профилях и не работает с чужой базой.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LoadTestProtectionTest {

    private final ApplicationContextRunner loadTest = new ApplicationContextRunner()
            .withUserConfiguration(LoadTestConfig.class)
            .withInitializer(context -> context.getEnvironment().setActiveProfiles("loadtest"));

    @Autowired
    private MockMvc mockMvc;

    @Test
    void setupPathIsClosedOutsideOfLoadTest() throws Exception {
        mockMvc.perform(post("/api/loadtest/setup")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/loadtest/setup").with(csrf())).andExpect(redirectedUrl("/login"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "jdbc:postgresql://localhost:5432/course_project_db",
            "jdbc:postgresql://localhost:5432/old_lms_loadtest",
            "jdbc:postgresql://localhost:5432/course_project_db?ApplicationName=/lms_loadtest"})
    void otherDatabaseStopsStartup(String url) {
        loadTest.withPropertyValues("spring.datasource.url=" + url).run(context ->
                assertThat(context).getFailure().hasMessageContaining("работает только с базой lms_loadtest"));
    }

    @Test
    void ownDatabaseIsAllowedAndServerIsLocal() throws Exception {
        var properties = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application-loadtest.properties"));

        assertThat(properties.getProperty("server.address")).isEqualTo("127.0.0.1");
        loadTest.withPropertyValues("spring.datasource.url=" + properties.getProperty("spring.datasource.url") + "?ssl=false")
                .run(context -> assertThat(context).hasNotFailed());
    }
}
