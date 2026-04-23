package com.prasad.warehouse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Warehouse Platform — Spring Boot 3 / Java 17 demonstration project.
 *
 * Showcases:
 *  - Java 17: records, sealed interfaces, pattern matching (instanceof)
 *  - Spring Boot 3: REST APIs, validation, JPA, actuator
 *  - Event-driven design pattern (in-memory for demo; swap Kafka in prod)
 *  - Clean layered architecture: Controller → Service → Repository
 *  - Comprehensive unit + integration tests (JUnit 5, Mockito, MockMvc)
 */
@SpringBootApplication
public class WarehousePlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(WarehousePlatformApplication.class, args);
    }
}
