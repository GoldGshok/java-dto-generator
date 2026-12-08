package io.github.goldgshok.dtogenerator.service.generation.support;

import io.github.goldgshok.dtogenerator.model.GenerationContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.ParameterizedTypeName;
import com.palantir.javapoet.TypeName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TypeResolverTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private GenerationContext context;
    private TypeResolver typeResolver;

    @BeforeEach
    void setUp() {
        context = GenerationContext.builder()
                .basePackage("com.example")
                .typeOverrides(new HashMap<>())
                .allSchemas(new HashMap<>())
                .build();
        typeResolver = new TypeResolver(context);
    }

    @Test
    void resolveType_nullField_returnsObject() {
        // Given
        JsonNode field = null;
        // When
        var result = typeResolver.resolveType(field, "fieldName", "path", "NestedName");
        // Then
        assertEquals(TypeName.get(Object.class), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_overrideFieldPath_usesOverride() {
        // Given
        context.getTypeOverrides().put("some.path.field", "java.time.LocalDateTime");
        var field = objectMapper.createObjectNode();
        // When
        var result = typeResolver.resolveType(field, "field", "some.path.field", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("java.time.LocalDateTime"), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_overrideFieldName_usesOverride() {
        // Given
        context.getTypeOverrides().put("field", "java.time.LocalDate");
        var field = objectMapper.createObjectNode();
        // When
        var result = typeResolver.resolveType(field, "field", "some.path", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("java.time.LocalDate"), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_overrideWithGenericType_parsed() {
        // Given
        context.getTypeOverrides().put("some.path.field", "java.util.List<java.lang.Integer>");
        var field = objectMapper.createObjectNode()
                .put("type", "array");
        // When
        var result = typeResolver.resolveType(field, "field", "some.path.field", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "List"),
                ClassName.get("java.lang", "Integer"));
        assertEquals(expectedType, result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_xJavaType_usedInsteadOfBaseLogic() {
        // Given: base logic would return Instant for format=date-time, but x-java-type takes precedence
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "date-time")
                .put("x-java-type", "java.time.LocalDateTime");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("java.time.LocalDateTime"), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_xJavaType_withGenericType_parsed() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "array")
                .put("x-java-type", "java.util.List<java.lang.Integer>");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "List"),
                ClassName.get("java.lang", "Integer"));
        assertEquals(expectedType, result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_xJavaType_onArrayItems_usedForElementType() {
        // Given: x-java-type is set on items only, the array itself has none
        var items = objectMapper.createObjectNode()
                .put("type", "integer")
                .put("format", "int32")
                .put("x-java-type", "java.lang.Long");
        var field = objectMapper.createObjectNode()
                .put("type", "array")
                .set("items", items);
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "List"),
                ClassName.get("java.lang", "Long"));
        assertEquals(expectedType, result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_arrayWithRefItemsAndXJavaType_refWins() {
        // Given: the pin points to the source-service class, but the items $ref defines the structure
        var refSchema = objectMapper.createObjectNode()
                .put("type", "object")
                .put("description", "seller");
        context.getAllSchemas().put("com.example.garage.dto.SellerDto", refSchema);
        var items = objectMapper.createObjectNode()
                .put("$ref", "#/components/schemas/com.example.garage.dto.SellerDto");
        var field = objectMapper.createObjectNode()
                .put("type", "array")
                .put("x-java-type", "java.util.List<com.example.garage.dto.SellerDto>")
                .set("items", items);
        // When
        var result = typeResolver.resolveType(field, "sellers", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "List"),
                ClassName.get("com.example", "SellerDto"));
        assertEquals(expectedType, result.getType());
        assertEquals(1, result.getTasks().size());
        assertEquals("SellerDto", result.getTasks().getFirst().getClassName());
    }

    @Test
    void resolveType_arrayWithScalarItemsAndXJavaType_itemsTypeWins() {
        // Given: the array-level pin says List<Long>, but items resolve to Integer
        var items = objectMapper.createObjectNode()
                .put("type", "integer");
        var field = objectMapper.createObjectNode()
                .put("type", "array")
                .put("x-java-type", "java.util.List<java.lang.Long>")
                .set("items", items);
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "List"),
                ClassName.bestGuess("Integer"));
        assertEquals(expectedType, result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_objectWithPropertiesAndXJavaType_nestedClassWins() {
        // Given: the pin points to an external class, but the field has its own properties
        var field = objectMapper.createObjectNode()
                .put("type", "object")
                .put("x-java-type", "com.example.garage.dto.ExternalDto");
        var props = field.putObject("properties");
        props.putObject("name").put("type", "string");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "NestedObject");
        // Then
        assertEquals(ClassName.get("com.example", "NestedObject"), result.getType());
        assertEquals(1, result.getTasks().size());
        assertEquals("NestedObject", result.getTasks().getFirst().getClassName());
    }

    @Test
    void resolveType_objectWithAdditionalPropertiesRefAndXJavaType_refWins() {
        // Given: the pin points to the source-service class, but the additionalProperties $ref wins
        var refSchema = objectMapper.createObjectNode()
                .put("type", "object")
                .put("description", "seller");
        context.getAllSchemas().put("com.example.garage.dto.SellerDto", refSchema);
        var additionalProperties = objectMapper.createObjectNode()
                .put("$ref", "#/components/schemas/com.example.garage.dto.SellerDto");
        var field = objectMapper.createObjectNode()
                .put("type", "object")
                .put("x-java-type", "java.util.Map<java.lang.String, com.example.garage.dto.SellerDto>")
                .set("additionalProperties", additionalProperties);
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "Map"),
                ClassName.bestGuess("String"),
                ClassName.get("com.example", "SellerDto"));
        assertEquals(expectedType, result.getType());
        assertEquals(1, result.getTasks().size());
        assertEquals("SellerDto", result.getTasks().getFirst().getClassName());
    }

    @Test
    void resolveType_overrideTakesPrecedenceOverXJavaType() {
        // Given
        context.getTypeOverrides().put("some.path.field", "java.time.Instant");
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "date-time")
                .put("x-java-type", "java.time.LocalDateTime");
        // When
        var result = typeResolver.resolveType(field, "field", "some.path.field", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("java.time.Instant"), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_xJavaTypeBlank_fallsBackToBaseLogic() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "date-time")
                .put("x-java-type", "   ");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.get("java.time", "Instant"), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_xJavaTypeNullNode_fallsBackToBaseLogic() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "date-time");
        field.putNull("x-java-type");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.get("java.time", "Instant"), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_xJavaTypeMalformed_throwsIllegalStateException() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("x-java-type", "java.util.List<java.lang.Integer");
        // When / Then
        var exception = assertThrows(IllegalStateException.class,
                () -> typeResolver.resolveType(field, "field", "some.path.field", "Nested"));
        assertTrue(exception.getMessage().contains("some.path.field"));
    }

    @Test
    void resolveType_ref_resolvesRef() {
        // Given
        var refSchema = objectMapper.createObjectNode()
                .put("type", "object")
                .put("description", "ref target");
        context.getAllSchemas().put("TargetDto", refSchema);
        var field = objectMapper.createObjectNode()
                .put("$ref", "#/components/schemas/TargetDto");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.get("com.example", "TargetDto"), result.getType());
        assertEquals(1, result.getTasks().size());
        assertEquals("TargetDto", result.getTasks().getFirst().getClassName());
    }

    @Test
    void resolveType_refWithoutSchema_returnsEmptyTasks() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("$ref", "#/components/schemas/UnknownDto");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.get("com.example", "UnknownDto"), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_enum_returnsEnumTypeWithTask() {
        // Given
        var enumValues = objectMapper.createArrayNode()
                .add("VALUE1").add("VALUE2");
        var schema = objectMapper.createObjectNode()
                .set("enum", enumValues);
        // When
        var result = typeResolver.resolveType(schema, "field", "path", "MyEnum");
        // Then
        assertEquals(ClassName.get("com.example", "MyEnum"), result.getType());
        assertEquals(1, result.getTasks().size());
        assertEquals("MyEnum", result.getTasks().getFirst().getClassName());
    }

    @Test
    void resolveType_enumSingleValue_notTreatedAsEnum() {
        // Given
        var enumValues = objectMapper.createArrayNode()
                .add("ONLY_ONE");
        var schema = objectMapper.createObjectNode()
                .set("enum", enumValues);
        // When
        var result = typeResolver.resolveType(schema, "field", "path", "MyEnum");
        // Then: single enum value -> not an enum, treated as object without properties -> Map<String,String>
        assertInstanceOf(ParameterizedTypeName.class, result.getType());
    }

    @Test
    void resolveType_string_default() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("String"), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_string_uuid() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "uuid");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.get("java.util", "UUID"), result.getType());
    }

    @Test
    void resolveType_string_dateTime() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "date-time");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.get("java.time", "Instant"), result.getType());
    }

    @Test
    void resolveType_string_date() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "date");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.get("java.time", "LocalDate"), result.getType());
    }

    @Test
    void resolveType_string_time() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "time");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.get("java.time", "LocalTime"), result.getType());
    }

    @Test
    void resolveType_string_byte() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "byte");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(TypeName.get(byte[].class), result.getType());
    }

    @Test
    void resolveType_string_binary() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "string")
                .put("format", "binary");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(TypeName.get(byte[].class), result.getType());
    }

    @Test
    void resolveType_integer_int32() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "integer")
                .put("format", "int32");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("Integer"), result.getType());
    }

    @Test
    void resolveType_integer_int64() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "integer")
                .put("format", "int64");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("Long"), result.getType());
    }

    @Test
    void resolveType_integer_default() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "integer");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("Integer"), result.getType());
    }

    @Test
    void resolveType_number_float() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "number")
                .put("format", "float");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("Float"), result.getType());
    }

    @Test
    void resolveType_number_double() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "number")
                .put("format", "double");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("Double"), result.getType());
    }

    @Test
    void resolveType_number_default() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "number");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.get("java.math", "BigDecimal"), result.getType());
    }

    @Test
    void resolveType_boolean() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "boolean");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(ClassName.bestGuess("Boolean"), result.getType());
    }

    @Test
    void resolveType_array_list() {
        // Given
        var items = objectMapper.createObjectNode()
                .put("type", "string");
        var field = objectMapper.createObjectNode()
                .put("type", "array")
                .set("items", items);
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(ClassName.get("java.util", "List"), ClassName.bestGuess("String"));
        assertEquals(expectedType, result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_array_set() {
        // Given
        var items = objectMapper.createObjectNode()
                .put("type", "string");
        var field = objectMapper.createObjectNode()
                .put("type", "array")
                .put("uniqueItems", true)
                .set("items", items);
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(ClassName.get("java.util", "Set"), ClassName.bestGuess("String"));
        assertEquals(expectedType, result.getType());
    }

    @Test
    void resolveType_object_withAdditionalProperties() {
        // Given
        var additionalProps = objectMapper.createObjectNode()
                .put("type", "integer");
        var field = objectMapper.createObjectNode()
                .put("type", "object")
                .set("additionalProperties", additionalProps);
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "Map"),
                ClassName.bestGuess("String"),
                ClassName.bestGuess("Integer"));
        assertEquals(expectedType, result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_object_withoutProperties_returnsMapStringString() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "object");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get(Map.class),
                ClassName.bestGuess("String"),
                ClassName.bestGuess("String"));
        assertEquals(expectedType, result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_object_withEmptyProperties_returnsMapStringString() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "object")
                .set("properties", objectMapper.createObjectNode());
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get(Map.class),
                ClassName.bestGuess("String"),
                ClassName.bestGuess("String"));
        assertEquals(expectedType, result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_object_withProperties_returnsNestedTypeWithTask() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "object");
        var props = field.putObject("properties");
        props.putObject("name").put("type", "string");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "NestedObject");
        // Then
        assertEquals(ClassName.get("com.example", "NestedObject"), result.getType());
        assertEquals(1, result.getTasks().size());
        assertEquals("NestedObject", result.getTasks().getFirst().getClassName());
        assertEquals("path", result.getTasks().getFirst().getClassPath());
        assertNotNull(result.getTasks().getFirst().getSchema());
    }

    @Test
    void resolveType_unknownType_returnsObject() {
        // Given
        var field = objectMapper.createObjectNode()
                .put("type", "unknown-type");
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then
        assertEquals(TypeName.get(Object.class), result.getType());
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void resolveType_noTypeField_treatedAsObject() {
        // Given
        var field = objectMapper.createObjectNode();
        // When
        var result = typeResolver.resolveType(field, "field", "path", "Nested");
        // Then: no type, no properties, no additionalProperties -> Map<String,String>
        var expectedType = ParameterizedTypeName.get(
                ClassName.get(Map.class),
                ClassName.bestGuess("String"),
                ClassName.bestGuess("String"));
        assertEquals(expectedType, result.getType());
        assertTrue(result.getTasks().isEmpty());
    }
}