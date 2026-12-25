package com.workspace.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * WorkspaceApplication — bootstrap entry point of the Collaborative Workspace API.
 *
 * <p>Architectural responsibility: starts the Spring Boot application context,
 * enables component scanning for every class below {@code com.workspace.app}
 * (controllers, services, repositories, security filters and configuration),
 * and activates auto-configuration for the embedded Tomcat server, Spring
 * Security, Spring Data JPA and Bean Validation.
 *
 * <p>Dependencies: none injected. All runtime dependencies (PostgreSQL driver,
 * JPA, Security, JJWT) are configured through {@code application.properties}
 * and the Maven build, not through code in this class.
 *
 * <p>Thread safety: this class has no mutable state. {@link #main(String[])}
 * runs once on the startup thread; the Spring context it creates is
 * thread-safe by design.
 *
 * @since 1.0.0
 */
@SpringBootApplication
public class WorkspaceApplication {

    /**
     * Starts the embedded web server and the Spring application context.
     *
     * <p>Business intent: this is the single launch point used by
     * {@code mvn spring-boot:run} and by the packaged executable JAR.
     *
     * @param args optional command-line arguments. Spring Boot accepts
     *             {@code --key=value} pairs here, for example
     *             {@code --server.port=9090}. Must not be {@code null}.
     * @throws org.springframework.beans.BeansException if bean creation fails,
     *             for example when the datasource URL, database password or
     *             JWT secret is missing or invalid.
     * @throws IllegalStateException if the context fails to start, for example
     *             when the server port is already in use or Hibernate schema
     *             validation ({@code ddl-auto=validate}) finds that the
     *             database does not match the entity model.
     */
    public static void main(String[] args) {
        SpringApplication.run(WorkspaceApplication.class, args);
    }
}
