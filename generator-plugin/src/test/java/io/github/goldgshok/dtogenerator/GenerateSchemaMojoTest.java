package io.github.goldgshok.dtogenerator;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class GenerateSchemaMojoTest {

    private static final String SCHEMA = """
            {
              "asyncapi": "3.0.0",
              "info": {
                "title": "garage-service",
                "version": "1.0.0"
              },
              "components": {
                "schemas": {
                  "com.example.garage.dto.CarDto": {
                    "type": "object",
                    "description": "Car",
                    "properties": {
                      "uuid": { "type": "string", "format": "uuid" },
                      "period": { "type": "string", "format": "date" },
                      "updateTimestamp": { "type": "string", "format": "date-time" },
                      "updateDate": { "type": "string", "format": "date-time" },
                      "price": { "type": "number" }
                    }
                  }
                }
              }
            }
            """;

    private HttpServer server;
    private Path configFile;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/schema", exchange -> {
            var bytes = SCHEMA.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();

        var yaml = """
                dto-generator:
                  output-dir: target/test-output
                  targets:
                    - url: %s
                      output-package: test
                      type-overrides:
                        updateDate: java.time.LocalDateTime
                      component-schemas:
                        - com.example.garage.dto.CarDto
                """.formatted("http://localhost:" + server.getAddress().getPort() + "/schema");
        configFile = Path.of("target", "test-config.yaml");
        Files.createDirectories(configFile.getParent());
        Files.writeString(configFile, yaml);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void execute_baseCase_success() throws Exception {
        var generateSchemaMojo = new GenerateSchemaMojo();
        generateSchemaMojo.setConfigFile(configFile.toFile());
        // When
        generateSchemaMojo.execute();
        // Then
        var expectedFile = Path.of("target", "test-output", "test", "CarDto.java");
        assertTrue(Files.exists(expectedFile), "Java file should be created");
    }
}