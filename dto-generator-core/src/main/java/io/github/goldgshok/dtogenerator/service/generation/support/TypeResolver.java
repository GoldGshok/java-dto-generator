package io.github.goldgshok.dtogenerator.service.generation.support;

import io.github.goldgshok.dtogenerator.model.GenerationContext;
import io.github.goldgshok.dtogenerator.service.generation.GenerationTask;
import io.github.goldgshok.dtogenerator.service.generation.TypeResolution;
import io.github.goldgshok.dtogenerator.util.NameUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.ParameterizedTypeName;
import com.palantir.javapoet.TypeName;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
public class TypeResolver {

    private static final String X_JAVA_TYPE = "x-java-type";

    private final GenerationContext context;

    @Nonnull
    public TypeResolution resolveType(@Nullable JsonNode field,
            @Nonnull String fieldName,
            @Nonnull String fieldPath,
            @Nonnull String nestedName) {

        if (field == null) {
            return new TypeResolution(TypeName.get(Object.class), List.of());
        }

        // 1. Override type from config Map
        var overrideType = findOverride(fieldName, fieldPath);
        if (overrideType != null) {
            return new TypeResolution(TypeNameParser.parse(overrideType, fieldPath), List.of());
        }

        // 2. Resolve ref object
        if (field.has("$ref")) {
            return resolveRef(field.get("$ref").asText(), fieldPath);
        }

        // 3. Resolve enum
        if (isEnum(field)) {
            return new TypeResolution(ClassName.get(context.getBasePackage(), nestedName),
                    List.of(new GenerationTask(nestedName, null, field, null)));
        }

        // 4. Resolve type from x-java-type schema extension. Ignored for structured fields:
        // the schema structure ($ref, enum, array items, object properties) wins, so nested
        // fields reference the generated classes instead of the source-service ones
        var xJavaType = field.get(X_JAVA_TYPE);
        if (xJavaType != null && xJavaType.isTextual() && !xJavaType.asText().isBlank() && !hasOwnStructure(field)) {
            return new TypeResolution(TypeNameParser.parse(xJavaType.asText(), fieldPath), List.of());
        }

        // 5. Resolve primitive, array, object types
        var type = getType(field);
        var format = field.has("format") ? field.get("format").asText() : "";

        return switch (type) {
            case "string", "integer", "number", "boolean" -> resolvePrimitive(type, format);
            case "array" -> resolveArray(field, nestedName, fieldPath);
            case "object" -> resolveObject(field, nestedName, fieldPath);
            default -> new TypeResolution(TypeName.get(Object.class), List.of());
        };
    }

    @Nonnull
    private String getType(JsonNode field) {
        if (!field.has("type")) {
            return "object";
        }
        var typeNode = field.get("type");
        if (typeNode.isTextual()) {
            return typeNode.asText();
        }
        if (typeNode.isArray()) {
            for (var type : typeNode) {
                if (!"null".equals(type.asText())) {
                    return type.asText();
                }
            }
            throw new IllegalStateException("Type contains only null: " + typeNode);
        }
        return "object";
    }

    @Nullable
    private String findOverride(String fieldName, String fieldPath) {
        var override = context.getTypeOverrides().get(fieldPath);
        return override != null ? override : context.getTypeOverrides().get(fieldName);
    }

    private boolean isEnum(@Nonnull JsonNode field) {
        return field.has("enum") && field.get("enum").size() > 1;
    }

    private boolean hasOwnStructure(@Nonnull JsonNode field) {
        if (field.has("$ref") || isEnum(field)) {
            return true;
        }
        return switch (getType(field)) {
            case "array" -> field.hasNonNull("items");
            case "object" -> !field.path("properties").isEmpty()
                    || field.path("additionalProperties").isObject();
            default -> false;
        };
    }

    @Nonnull
    private TypeResolution resolveRef(@Nonnull String ref, @Nonnull String fieldPath) {
        var refName = ref.substring(ref.lastIndexOf('/') + 1);
        var className = NameUtils.getClassName(refName);
        var refSchema = context.getAllSchemas().get(refName);
        var tasks = refSchema != null
                ? List.of(new GenerationTask(className, fieldPath, refSchema, null))
                : List.<GenerationTask>of();
        return new TypeResolution(ClassName.get(context.getBasePackage(), className), tasks);
    }

    @Nonnull
    private TypeResolution resolvePrimitive(@Nonnull String type, @Nonnull String format) {
        var typeName = switch (type) {
            case "string" -> switch (format) {
                case "uuid" -> ClassName.get("java.util", "UUID");
                case "date-time" -> ClassName.get("java.time", "Instant");
                case "date" -> ClassName.get("java.time", "LocalDate");
                case "time" -> ClassName.get("java.time", "LocalTime");
                case "byte", "binary" -> TypeName.get(byte[].class);
                default -> ClassName.bestGuess("String");
            };
            case "integer" -> "int64".equals(format) ? ClassName.bestGuess("Long") : ClassName.bestGuess("Integer");
            case "number" -> switch (format) {
                case "float" -> ClassName.bestGuess("Float");
                case "double" -> ClassName.bestGuess("Double");
                default -> ClassName.get("java.math", "BigDecimal");
            };
            case "boolean" -> ClassName.bestGuess("Boolean");
            default -> TypeName.get(Object.class);
        };
        return new TypeResolution(typeName, List.of());
    }

    @Nonnull
    private TypeResolution resolveArray(@Nonnull JsonNode field, @Nonnull String nestedName, @Nonnull String fieldPath) {
        var items = field.get("items");
        var typeResolution = resolveType(items, "items", fieldPath, nestedName + "Item");
        var collectionType = field.has("uniqueItems") && field.get("uniqueItems").asBoolean() ? "Set" : "List";
        return new TypeResolution(
                ParameterizedTypeName.get(ClassName.get("java.util", collectionType), typeResolution.getType()),
                typeResolution.getTasks());
    }

    @Nonnull
    private TypeResolution resolveObject(@Nonnull JsonNode field, @Nonnull String nestedName, @Nonnull String fieldPath) {
        if (field.has("additionalProperties")) {
            var typeResolution = resolveType(field.get("additionalProperties"),
                    "additionalProperties",
                    fieldPath,
                    nestedName + "Value");
            var mapType = ParameterizedTypeName.get(ClassName.get("java.util", "Map"),
                    ClassName.bestGuess("String"),
                    typeResolution.getType());
            return new TypeResolution(mapType, typeResolution.getTasks());
        }
        if (!field.has("properties") || field.get("properties").isEmpty()) {
            return new TypeResolution(
                    ParameterizedTypeName.get(ClassName.get(Map.class),
                            ClassName.bestGuess("String"),
                            ClassName.bestGuess("String")),
                    List.of());
        }
        return new TypeResolution(ClassName.get(context.getBasePackage(), nestedName),
                List.of(new GenerationTask(nestedName, fieldPath, field, null)));
    }
}
