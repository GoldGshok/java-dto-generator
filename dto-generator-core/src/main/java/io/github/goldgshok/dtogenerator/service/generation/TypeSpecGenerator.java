package io.github.goldgshok.dtogenerator.service.generation;

import io.github.goldgshok.dtogenerator.service.generation.support.SupportRegistry;
import io.github.goldgshok.dtogenerator.service.generation.support.TypeResolver;
import io.github.goldgshok.dtogenerator.util.NameUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.palantir.javapoet.AnnotationSpec;
import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.FieldSpec;
import com.palantir.javapoet.TypeName;
import com.palantir.javapoet.TypeSpec;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;

import javax.lang.model.element.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

@RequiredArgsConstructor
public class TypeSpecGenerator {

    private final SupportRegistry supportRegistry;
    private final TypeResolver typeResolver;
    private final String basePackage;

    @Nonnull
    public GenerationResult generate(@Nonnull GenerationTask task) {
        return task.getSchema().has("enum") ? generateEnum(task) : generateClass(task);
    }

    private GenerationResult generateEnum(@Nonnull GenerationTask task) {
        var enumBuilder = TypeSpec.enumBuilder(task.getClassName())
                .addModifiers(Modifier.PUBLIC);

        var schema = task.getSchema();

        if (schema.has("description")) {
            enumBuilder.addJavadoc("$L\n", schema.get("description").asText());
        }

        for (var enumValue : schema.get("enum")) {
            var enumConst = enumValue.asText().toUpperCase().replaceAll("[^A-Z0-9_]", "_");
            enumBuilder.addEnumConstant(enumConst);
        }

        return new GenerationResult(List.of(enumBuilder.build()), List.of());
    }

    private GenerationResult generateClass(@Nonnull GenerationTask task) {
        var schema = task.getSchema();
        var classBuilder = createClassBuilder(task.getClassName(), schema, task.getBaseInterface());
        List<TypeSpec> specs = new ArrayList<>();
        List<GenerationTask> tasks = new ArrayList<>();

        Set<String> required = new HashSet<>();
        if (schema.has("required")) {
            schema.get("required").forEach(r -> required.add(r.asText()));
        }

        var generators = supportRegistry.findForSchema(schema);
        if (!generators.isEmpty()) {
            for (var generator : generators) {
                classBuilder.addAnnotation(generator.getAnnotationSpec());
                specs.add(generator.generate(basePackage, task.getClassName()));
            }
        } else {
            classBuilder.addAnnotation(ClassName.get("com.fasterxml.jackson.databind.annotation", "JsonSerialize"));
            classBuilder.addAnnotation(ClassName.get("com.fasterxml.jackson.databind.annotation", "JsonDeserialize"));
        }

        var properties = schema.get("properties");
        if (properties != null) {
            for (var fieldName : iterable(properties.fieldNames())) {
                var field = properties.get(fieldName);
                var fieldPath = task.getClassPath() + "." + fieldName;
                var fieldResolution = getFieldSpec(task.getClassName(), fieldPath, fieldName, field, required);
                classBuilder.addField(fieldResolution.fieldSpec());
                specs.addAll(fieldResolution.typeSpecs());
                tasks.addAll(fieldResolution.tasks());
            }
        }
        specs.add(classBuilder.build());
        return new GenerationResult(specs, tasks);
    }

    private TypeSpec.Builder createClassBuilder(@Nonnull String className,
            @Nonnull JsonNode schema,
            @Nullable String baseInterface) {
        var classBuilder = TypeSpec.classBuilder(className)
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(ClassName.get("lombok", "Data"))
                .addAnnotation(ClassName.get("lombok", "Builder"))
                .addAnnotation(ClassName.get("lombok", "NoArgsConstructor"))
                .addAnnotation(ClassName.get("lombok", "AllArgsConstructor"))
                .addAnnotation(AnnotationSpec.builder(ClassName.get("com.fasterxml.jackson.annotation", "JsonInclude"))
                        .addMember("value", "$T.NON_NULL", ClassName.get("com.fasterxml.jackson.annotation.JsonInclude", "Include"))
                        .build())
                .addAnnotation(AnnotationSpec.builder(ClassName.get("com.fasterxml.jackson.annotation", "JsonIgnoreProperties"))
                        .addMember("ignoreUnknown", "true")
                        .build());

        if (baseInterface != null) {
            classBuilder.addSuperinterface(ClassName.bestGuess(baseInterface));
        }

        if (schema.has("deprecated") && schema.get("deprecated").asBoolean()) {
            var deprecatedAnnotation = AnnotationSpec.builder(ClassName.bestGuess("Deprecated"))
                    .addMember("forRemoval", "$L", true)
                    .build();
            classBuilder.addAnnotation(deprecatedAnnotation);
        }

        if (schema.has("description")) {
            classBuilder.addJavadoc("$L\n", schema.get("description").asText());
        }

        return classBuilder;
    }

    private <T> Iterable<T> iterable(Iterator<T> iterator) {
        return () -> iterator;
    }

    private FieldResolution getFieldSpec(@Nonnull String className,
            @Nonnull String fieldPath,
            @Nonnull String fieldName,
            @Nonnull JsonNode field,
            @Nonnull Set<String> required) {
        var nestedName = className + NameUtils.capitalize(fieldName);
        var typeResolution = typeResolver.resolveType(field, fieldName, fieldPath, nestedName);

        var fieldBuilder = FieldSpec.builder(typeResolution.getType(), NameUtils.toCamelCase(fieldName), Modifier.PRIVATE);

        var schemaAnnotation = getSchemaAnnotation(fieldName, field, required);
        fieldBuilder.addAnnotation(schemaAnnotation);

        var annotationSpecs = addSerializationAnnotation(fieldBuilder, typeResolution.getType());

        if (field.has("deprecated") && field.get("deprecated").asBoolean()) {
            var deprecatedAnnotation = AnnotationSpec.builder(ClassName.bestGuess("Deprecated"))
                    .addMember("forRemoval", "$L", true)
                    .build();
            fieldBuilder.addAnnotation(deprecatedAnnotation);
        }
        return new FieldResolution(fieldBuilder.build(), typeResolution.getTasks(), annotationSpecs);
    }

    private static AnnotationSpec getSchemaAnnotation(String fieldName, JsonNode field, Set<String> required) {
        var schemaAnnotation = AnnotationSpec.builder(ClassName.get("io.swagger.v3.oas.annotations.media", "Schema"));
        if (field.has("description")) {
            schemaAnnotation.addMember("description", "$S", field.get("description").asText());
        }
        if (field.has("example")) {
            schemaAnnotation.addMember("example", "$S", field.get("example").asText());
        }
        var requiredMode = required.contains(fieldName) ? "REQUIRED" : "NOT_REQUIRED";
        schemaAnnotation.addMember("requiredMode", "$T.$L",
                ClassName.bestGuess("io.swagger.v3.oas.annotations.media.Schema.RequiredMode"), requiredMode);
        return schemaAnnotation.build();
    }

    private List<TypeSpec> addSerializationAnnotation(@Nonnull FieldSpec.Builder fieldBuilder, @Nonnull TypeName type) {
        var generators = supportRegistry.findForType(type);
        var annotationSpec = new ArrayList<TypeSpec>();
        for (var generator : generators) {
            var typeSpec = generator.generate();
            annotationSpec.add(typeSpec);
            fieldBuilder.addAnnotation(generator.getAnnotationSpec());
        }
        return annotationSpec;
    }

    private record FieldResolution(FieldSpec fieldSpec, List<GenerationTask> tasks, List<TypeSpec> typeSpecs) {}

}
