package com.project.configs;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

/**
 * Защита профиля loadtest от запуска на рабочей базе.
 * <p>
 * В этом профиле Hibernate при старте пересоздаёт таблицы, а эндпоинт подготовки данных их очищает,
 * поэтому подключаться можно только к отдельной базе.
 */
@Configuration
@Profile("loadtest")
public class LoadTestConfig {

    static final String DATABASE = "lms_loadtest";

    /**
     * Останавливает запуск, если база другая. Выполняется до создания бинов, то есть раньше Hibernate.
     */
    @Bean
    static BeanFactoryPostProcessor loadTestDatabaseGuard(Environment environment) {
        return _ -> {
            String url = environment.getProperty("spring.datasource.url", "");
            String address = url.split("\\?", 2)[0];
            if (!address.endsWith("/" + DATABASE)) {
                throw new IllegalStateException(
                        "Профиль loadtest стирает данные и работает только с базой " + DATABASE + ", а указана " + address);
            }
        };
    }
}
