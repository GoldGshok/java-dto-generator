package io.github.goldgshok.dtogenerator.model;

import io.github.goldgshok.dtogenerator.config.GeneratorProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.palantir.javapoet.TypeSpec;
import jakarta.annotation.Nonnull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerationContext {

    private String basePackage;
    private String baseInterface;
    private Map<String, String> typeOverrides;
    private Map<String, JsonNode> allSchemas;
    private List<String> componentSchemas;
    private Map<String, TypeSpec> generatedSpecs;

    public static GenerationContext of(@Nonnull JsonNode root, @Nonnull GeneratorProperties.SchemaTarget schemaTarget) {
        var schemas = root.at("/components/schemas");
        if (schemas.isMissingNode()) {
            log.error("No schemas found");
            return null;
        }
        Map<String, JsonNode> allSchemas = new HashMap<>();
        schemas.fieldNames().forEachRemaining(name -> allSchemas.put(name, schemas.get(name)));
        return GenerationContext.builder()
                .allSchemas(allSchemas)
                .componentSchemas(schemaTarget.getComponentSchemas())
                .basePackage(schemaTarget.getOutputPackage())
                .baseInterface(schemaTarget.getBaseInterface())
                .typeOverrides(schemaTarget.getTypeOverrides())
                .generatedSpecs(new HashMap<>())
                .build();
    }

}
