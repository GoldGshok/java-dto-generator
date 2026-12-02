package io.github.goldgshok.dtogenerator.service;

import io.github.goldgshok.dtogenerator.config.GeneratorProperties;
import io.github.goldgshok.dtogenerator.exception.LoadSchemaException;
import io.github.goldgshok.dtogenerator.model.GenerationContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.palantir.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GeneratorServiceTest {

    @Mock
    private GeneratorProperties generatorProperties;
    @Mock
    private SchemaLoader schemaLoader;
    @Mock
    private SchemaResolver schemaResolver;
    @Mock
    private JavaFileWriter javaFileWriter;
    @InjectMocks
    private GeneratorService generatorService;

    @Test
    void generate_baseCase_success() {
        var schemaTarget = new GeneratorProperties.SchemaTarget("url",
                "outputPackage",
                "com.example.ITest",
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of("com.example.File"));
        when(generatorProperties.getTargets()).thenReturn(List.of(schemaTarget));
        var mockJsonNode = mock(JsonNode.class);
        var mockSchemasNode = mock(JsonNode.class);
        when(mockJsonNode.at("/components/schemas")).thenReturn(mockSchemasNode);
        when(mockSchemasNode.isMissingNode()).thenReturn(false);
        when(mockSchemasNode.fieldNames()).thenReturn(Collections.emptyIterator());
        when(schemaLoader.load(schemaTarget.getUrl())).thenReturn(mockJsonNode);
        var mockTypeSpec = mock(TypeSpec.class);
        when(schemaResolver.generate(any(GenerationContext.class)))
                .thenReturn(List.of(mockTypeSpec));
        // When
        generatorService.generate();
        // Then
        verify(schemaLoader).load(schemaTarget.getUrl());
        verify(schemaResolver).generate(any());
        verify(javaFileWriter).write(mockTypeSpec, schemaTarget.getOutputPackage(), generatorProperties.getOutputDir());
    }

    @Test
    void generate_emptyTargets_notGenerated() {
        when(generatorProperties.getTargets()).thenReturn(List.of());
        // When
        generatorService.generate();
        // Then
        verifyNoInteractions(schemaLoader);
        verifyNoInteractions(schemaResolver);
        verifyNoInteractions(javaFileWriter);
    }

    @Test
    void generate_notLoadSchema_stopProcessing() {
        var schemaTarget = new GeneratorProperties.SchemaTarget("url",
                "outputPackage",
                "com.example.ITest",
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of("com.example.File"));
        when(generatorProperties.getTargets()).thenReturn(List.of(schemaTarget));
        when(schemaLoader.load(schemaTarget.getUrl())).thenThrow(LoadSchemaException.class);
        // When
        generatorService.generate();
        // Then
        verify(schemaLoader).load(schemaTarget.getUrl());
        verifyNoInteractions(schemaResolver);
        verifyNoInteractions(javaFileWriter);
    }

    @Test
    void generate_notResolveSchema_stopProcessing() {
        var schemaTarget = new GeneratorProperties.SchemaTarget("url",
                "outputPackage",
                "com.example.ITest",
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of("com.example.File"));
        when(generatorProperties.getTargets()).thenReturn(List.of(schemaTarget));
        var mockJsonNode = mock(JsonNode.class);
        var mockSchemasNode = mock(JsonNode.class);
        when(mockJsonNode.at("/components/schemas")).thenReturn(mockSchemasNode);
        when(mockSchemasNode.isMissingNode()).thenReturn(false);
        when(mockSchemasNode.fieldNames()).thenReturn(Collections.emptyIterator());
        when(schemaLoader.load(schemaTarget.getUrl())).thenReturn(mockJsonNode);
        when(schemaResolver.generate(any(GenerationContext.class)))
                .thenThrow(RuntimeException.class);
        // When
        generatorService.generate();
        // Then
        verify(schemaLoader).load(schemaTarget.getUrl());
        verify(schemaResolver).generate(any());
        verifyNoInteractions(javaFileWriter);
    }

    @Test
    void generate_nullContext_stopProcessing() {
        var schemaTarget = new GeneratorProperties.SchemaTarget("url",
                "outputPackage",
                "com.example.ITest",
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of("com.example.File"));
        when(generatorProperties.getTargets()).thenReturn(List.of(schemaTarget));
        var mockJsonNode = mock(JsonNode.class);
        var mockSchemasNode = mock(JsonNode.class);
        when(mockJsonNode.at("/components/schemas")).thenReturn(mockSchemasNode);
        when(mockSchemasNode.isMissingNode()).thenReturn(true);
        when(schemaLoader.load(schemaTarget.getUrl())).thenReturn(mockJsonNode);
        // When
        generatorService.generate();
        // Then
        verify(schemaLoader).load(schemaTarget.getUrl());
        verifyNoInteractions(schemaResolver);
        verifyNoInteractions(javaFileWriter);
    }

}