package io.github.goldgshok.dtogenerator.service;

import io.github.goldgshok.dtogenerator.exception.LoadSchemaException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

class SchemaLoaderTest {

    private HttpServer server;
    private SchemaLoader schemaLoader;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.start();
        schemaLoader = new SchemaLoader(new ObjectMapper(), HttpClient.newHttpClient());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void load_baseCase_success() {
        // Given
        server.createContext("/schema", exchange -> respond(exchange, 200, "{\"components\": {\"schemas\": {}}}"));
        // When
        var jsonTree = schemaLoader.load(url());
        // Then
        Assertions.assertNotNull(jsonTree);
        Assertions.assertTrue(jsonTree.has("components"));
    }

    @Test
    void load_cantGetResponse_throwException() {
        // Given
        server.createContext("/schema", exchange -> respond(exchange, 500, ""));
        // When
        var exception = Assertions.assertThrows(LoadSchemaException.class, () -> schemaLoader.load(url()));
        // Then
        Assertions.assertNotNull(exception);
    }

    @Test
    void load_cantReadJson_throwException() {
        // Given
        server.createContext("/schema", exchange -> respond(exchange, 200, "not a json"));
        // When
        var exception = Assertions.assertThrows(LoadSchemaException.class, () -> schemaLoader.load(url()));
        // Then
        Assertions.assertNotNull(exception);
    }

    @Test
    void load_unreachableHost_throwException() {
        // When
        var exception = Assertions.assertThrows(LoadSchemaException.class,
                () -> schemaLoader.load("http://localhost:1/schema"));
        // Then
        Assertions.assertNotNull(exception);
    }

    private String url() {
        return "http://localhost:" + server.getAddress().getPort() + "/schema";
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            exchange.getResponseBody().write(bytes);
        }
        exchange.close();
    }
}