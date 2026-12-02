package io.github.goldgshok.dtogenerator.service;

import io.github.goldgshok.dtogenerator.exception.LoadSchemaException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Nonnull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Slf4j
@RequiredArgsConstructor
public class SchemaLoader {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Nonnull
    public JsonNode load(@Nonnull String url) {
        var request = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        try {
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("HTTP status " + response.statusCode() + " from " + url);
            }
            return objectMapper.readTree(response.body());
        } catch (Exception e) {
            log.error("Failed to load schema from {}, {}", url, e.getMessage());
            throw new LoadSchemaException(e);
        }
    }

}
