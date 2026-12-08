package io.github.goldgshok.dtogenerator.service;

import io.github.goldgshok.dtogenerator.config.GeneratorProperties;
import io.github.goldgshok.dtogenerator.model.GenerationContext;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalDateDeserializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalDateTimeDeserializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalizedStringDeserializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalizedStringSerializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.SchemaClassGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.SupportRegistry;
import io.github.goldgshok.dtogenerator.service.generation.support.TypeClassGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.FieldSpec;
import com.palantir.javapoet.ParameterizedTypeName;
import com.palantir.javapoet.TypeName;
import com.palantir.javapoet.TypeSpec;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SchemaResolverTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final TypeClassGenerator localDateDeserializerGenerator = new LocalDateDeserializerGenerator();
    private final TypeClassGenerator localDateTimeDeserializerGenerator = new LocalDateTimeDeserializerGenerator();
    private final SchemaClassGenerator localizedStringSerializerGenerator = new LocalizedStringSerializerGenerator();
    private final SchemaClassGenerator localizedStringDeserializerGenerator = new LocalizedStringDeserializerGenerator();

    private SchemaResolver schemaResolver;

    @BeforeEach
    void setUp() {
        var supportRegistry = new SupportRegistry(
                List.of(localDateDeserializerGenerator, localDateTimeDeserializerGenerator),
                List.of(localizedStringSerializerGenerator, localizedStringDeserializerGenerator)
        );
        schemaResolver = new SchemaResolver(supportRegistry);
    }

    @Test
    void generate_baseCase_success() {
        // Given
        var schema = readDocsJson();
        var schemaTarget = new GeneratorProperties.SchemaTarget(null,
                "target.test-output",
                "com.example.ITest",
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of("com.example.garage.dto.TelemetryDto", "com.example.garage.dto.CarDto"));
        var context = GenerationContext.of(schema, schemaTarget);
        // When
        var typeSpecs = schemaResolver.generate(context);
        // Then
        Assertions.assertNotNull(typeSpecs);
        Assertions.assertEquals(4, typeSpecs.size());
    }

    @Test
    void generate_checkFields_success() {
        // Given
        var schema = readDocsJson();
        var schemaTarget = new GeneratorProperties.SchemaTarget(null,
                "target.test-output",
                "com.example.ITest",
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of("com.example.garage.dto.CarDto"));
        var context = GenerationContext.of(schema, schemaTarget);
        // When
        var typeSpecs = schemaResolver.generate(context);
        // Then
        Assertions.assertNotNull(typeSpecs);
        Assertions.assertEquals(3, typeSpecs.size());
        var typeSpec = typeSpecs.stream()
                .filter(ts -> "CarDto".equals(ts.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("CarDto was not generated"));
        Assertions.assertNotNull(typeSpec);
        assertEquals("CarDto", typeSpec.name());
        assertEquals(8, typeSpec.fieldSpecs().size());
        assertFields(typeSpec.fieldSpecs());
    }

    @Test
    void generate_xJavaType_resolvedFromSchema() {
        // Given: all MaintenanceDto field types come from x-java-type, type-overrides is empty
        var schema = readDocsJson();
        var schemaTarget = new GeneratorProperties.SchemaTarget(null,
                "target.test-output",
                "com.example.ITest",
                Map.of(),
                List.of("com.example.garage.dto.MaintenanceDto"));
        var context = GenerationContext.of(schema, schemaTarget);
        // When
        var typeSpecs = schemaResolver.generate(context);
        // Then
        Assertions.assertNotNull(typeSpecs);
        // the DTO itself, the nested SellerDto resolved via items $ref,
        // and MultiFormatLocalDateTimeDeserializer for updateDate
        Assertions.assertEquals(3, typeSpecs.size());
        var typeSpec = typeSpecs.stream()
                .filter(ts -> "MaintenanceDto".equals(ts.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("MaintenanceDto was not generated"));
        assertEquals(19, typeSpec.fieldSpecs().size());
        assertEquals(
                ParameterizedTypeName.get(
                        ClassName.get("java.util", "List"),
                        ClassName.get("java.lang", "Integer")),
                fieldByName(typeSpec, "serviceTypesId").type(),
                "Wrong type for field serviceTypesId");
        assertEquals(
                ParameterizedTypeName.get(
                        ClassName.get("java.util", "List"),
                        ClassName.get("target.test-output", "SellerDto")),
                fieldByName(typeSpec, "sellers").type(),
                "Wrong type for field sellers");
        assertEquals(TypeName.get(UUID.class), fieldByName(typeSpec, "carId").type(), "Wrong type for field carId");
        assertEquals(TypeName.get(Long.class), fieldByName(typeSpec, "actual").type(), "Wrong type for field actual");
        assertEquals(TypeName.get(LocalDateTime.class), fieldByName(typeSpec, "updateDate").type(), "Wrong type for field updateDate");
        var sellerSpec = typeSpecs.stream()
                .filter(ts -> "SellerDto".equals(ts.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("SellerDto was not generated"));
        assertEquals(2, sellerSpec.fieldSpecs().size());
    }

    @Test
    void generate_unknownComponentSchema_warnAndSkip() {
        // Given
        var schema = readDocsJson();
        var schemaTarget = new GeneratorProperties.SchemaTarget(null,
                "target.test-output",
                "com.example.ITest",
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of("com.example.garage.dto.UnknownDto"));
        var context = GenerationContext.of(schema, schemaTarget);
        // When
        var typeSpecs = schemaResolver.generate(context);
        // Then
        Assertions.assertNotNull(typeSpecs);
        Assertions.assertTrue(typeSpecs.isEmpty());
    }

    @Test
    void generate_noComponentSchemas_emptyResult() {
        // Given
        var schema = readDocsJson();
        var schemaTarget = new GeneratorProperties.SchemaTarget(null,
                "target.test-output",
                "com.example.ITest",
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of());
        var context = GenerationContext.of(schema, schemaTarget);
        // When
        var typeSpecs = schemaResolver.generate(context);
        // Then
        Assertions.assertNotNull(typeSpecs);
        Assertions.assertTrue(typeSpecs.isEmpty());
    }

    @Test
    void generate_unknownSchema_warnAndSkip() {
        // Given
        var schema = readDocsJson();
        var schemaTarget = new GeneratorProperties.SchemaTarget(null,
                "target.test-output",
                "com.example.ITest",
                Map.of("updateDate", "java.time.LocalDateTime"),
                List.of("com.example.garage.dto.CarDto", "com.example.garage.dto.UnknownDto"));
        var context = GenerationContext.of(schema, schemaTarget);
        // When
        var typeSpecs = schemaResolver.generate(context);
        // Then
        Assertions.assertNotNull(typeSpecs);
        // Only CarDto should be generated (3 specs), UnknownDto is skipped with warning
        Assertions.assertEquals(3, typeSpecs.size());
        Assertions.assertTrue(typeSpecs.stream().anyMatch(ts -> "CarDto".equals(ts.name())));
    }

    private JsonNode readDocsJson() {
        try (var stream = getClass().getClassLoader().getResourceAsStream("docs.json")) {
            Assertions.assertNotNull(stream, "Classpath resource not found: docs.json");
            return objectMapper.readTree(stream);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read docs.json", e);
        }
    }

    private FieldSpec fieldByName(TypeSpec typeSpec, String name) {
        return typeSpec.fieldSpecs().stream()
                .filter(f -> f.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Field " + name + " not found in " + typeSpec.name()));
    }

    private void assertFields(List<FieldSpec> fieldSpecs) {
        Map<String, TypeName> expectedFields = Map.of(
                "serviceCount", TypeName.get(Integer.class),
                "maintenanceCost", TypeName.get(BigDecimal.class),
                "period", TypeName.get(LocalDate.class),
                "inspectionCount", TypeName.get(Integer.class),
                "forSale", TypeName.get(boolean.class),
                "updateDate", TypeName.get(LocalDateTime.class),
                "updateTimestamp", TypeName.get(Instant.class),
                "uuid", TypeName.get(UUID.class)
        );

        fieldSpecs.forEach(field -> {
            var expectedType = expectedFields.get(field.name());
            Assertions.assertNotNull(expectedType, "Unexpected field: " + field.name());
            Assertions.assertEquals(expectedType, field.type(), "Wrong type for field " + field.name());
        });

        expectedFields.keySet().forEach(expectedName ->
                Assertions.assertTrue(
                        fieldSpecs.stream().anyMatch(f -> f.name().equals(expectedName)),
                        "Field " + expectedName + " not found in generated class"
                )
        );
    }
}