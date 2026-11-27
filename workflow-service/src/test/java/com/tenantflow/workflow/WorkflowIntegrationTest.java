package com.tenantflow.workflow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Testcontainers integration test skeleton: boots the workflow-service
 * against a real PostgreSQL 16 container and runs Flyway migrations.
 * Requires Docker. Disabled by default in CI's unit-test phase — run
 * explicitly with {@code mvn -Dtest=WorkflowIntegrationTest verify -pl workflow-service}.
 */
@SpringBootTest
@Testcontainers
class WorkflowIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("tenantflow_workflow")
            .withUsername("tenantflow")
            .withPassword("tenantflow");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        // Kafka is not required for context load: producer is lazy until first send.
        registry.add("spring.kafka.bootstrap-servers", () -> "localhost:9092");
    }

    @Test
    void contextLoadsAgainstRealPostgres() {
        // If Flyway + JPA validate against the real schema, the wiring is sound.
    }
}
