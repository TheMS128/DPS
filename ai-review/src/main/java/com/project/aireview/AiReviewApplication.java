package com.project.aireview;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Сервис черновиков проверки. С приложением связан только очередью в базе и общим хранилищем файлов.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AiReviewApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiReviewApplication.class, args);
    }
}
