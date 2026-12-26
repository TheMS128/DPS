package com.project.configs;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Включает фоновые задачи. В тестах они выключены, чтобы не менять данные посреди проверки: тест вызывает задачу сам.
 */
@Configuration
@Profile("!test")
@EnableScheduling
public class SchedulingConfig {
}
