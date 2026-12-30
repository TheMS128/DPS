package com.project.aireview.queue;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Включает опрос очереди. В тестах он выключен: тест обрабатывает задания сам.
 */
@Configuration
@Profile("!test")
@EnableScheduling
class SchedulingConfig {
}
