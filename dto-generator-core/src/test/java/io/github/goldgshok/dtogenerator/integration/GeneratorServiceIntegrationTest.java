package io.github.goldgshok.dtogenerator.integration;

import io.github.goldgshok.dtogenerator.config.GeneratorProperties;
import io.github.goldgshok.dtogenerator.service.GeneratorService;
import io.github.goldgshok.dtogenerator.service.JavaFileWriter;
import io.github.goldgshok.dtogenerator.service.SchemaLoader;
import io.github.goldgshok.dtogenerator.service.SchemaResolver;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalDateDeserializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalDateTimeDeserializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalizedStringDeserializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalizedStringSerializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.SupportRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end pipeline without Spring: loads the schema over HTTP, generates DTOs
 * and writes java files, with beans wired manually the same way as in GenerateSchemaMojo.
 */
class GeneratorServiceIntegrationTest {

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
                      "price": { "type": "number" },
                      "status": { "type": "string", "enum": ["NEW", "USED", "SOLD"] },
                      "forSale": { "type": "boolean", "x-java-type": "java.lang.Boolean" },
                      "owner": { "$ref": "#/components/schemas/com.example.garage.dto.OwnerDto" },
                      "sellers": {
                        "type": "array",
                        "items": { "$ref": "#/components/schemas/com.example.garage.dto.SellerDto" },
                        "x-java-type": "java.util.List<com.example.garage.dto.SellerDto>"
                      }
                    }
                  },
                  "com.example.garage.dto.OwnerDto": {
                    "type": "object",
                    "description": "Owner",
                    "properties": {
                      "name": { "type": "string" }
                    }
                  },
                  "com.example.garage.dto.SellerDto": {
                    "type": "object",
                    "description": "Seller",
                    "properties": {
                      "name": { "type": "string" },
                      "externalId": { "type": "string", "x-java-type": "java.util.UUID" }
                    }
                  }
                }
              }
            }
            """;

    private HttpServer server;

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
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void generate_endToEnd_createsJavaFiles() throws IOException {
        var generatorProperties = new GeneratorProperties();
        generatorProperties.setOutputDir("target/generated-test-dto");
        var target = new GeneratorProperties.SchemaTarget(
                "http://localhost:" + server.getAddress().getPort() + "/schema",
                "io.github.goldgshok.dtogenerator.itest",
                null,
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of("com.example.garage.dto.CarDto", "com.example.garage.dto.OwnerDto"));
        generatorProperties.setTargets(List.of(target));

        var supportRegistry = new SupportRegistry(
                List.of(new LocalDateDeserializerGenerator(), new LocalDateTimeDeserializerGenerator()),
                List.of(new LocalizedStringSerializerGenerator(), new LocalizedStringDeserializerGenerator()));
        var generatorService = new GeneratorService(
                generatorProperties,
                new SchemaLoader(new ObjectMapper(), HttpClient.newHttpClient()),
                new SchemaResolver(supportRegistry),
                new JavaFileWriter());

        generatorService.generate();

        var outputDir = Path.of("target", "generated-test-dto", "io", "github", "goldgshok", "dtogenerator", "itest");
        assertTrue(Files.exists(outputDir.resolve("CarDto.java")), "CarDto.java should be generated");
        assertTrue(Files.exists(outputDir.resolve("OwnerDto.java")), "OwnerDto.java should be generated");
        assertTrue(Files.exists(outputDir.resolve("SellerDto.java")), "SellerDto.java should be generated via items $ref");

        var carDto = Files.readString(outputDir.resolve("CarDto.java"));
        assertTrue(carDto.contains("private List<SellerDto> sellers;"), "sellers should reference the generated SellerDto");
        assertTrue(carDto.contains("private Boolean forSale;"), "scalar x-java-type should still be honored");
        assertFalse(carDto.contains("import java.lang."), "java.lang types must not be imported");
        assertFalse(carDto.contains("import com.example.garage.dto"), "source-service classes must not be imported");
    }

}
