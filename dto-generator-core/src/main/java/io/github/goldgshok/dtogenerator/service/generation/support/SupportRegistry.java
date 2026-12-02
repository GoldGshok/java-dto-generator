package io.github.goldgshok.dtogenerator.service.generation.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.palantir.javapoet.TypeName;
import lombok.RequiredArgsConstructor;

import java.util.List;

@RequiredArgsConstructor
public class SupportRegistry {

    private final List<TypeClassGenerator> typeClassGenerators;
    private final List<SchemaClassGenerator> schemaClassGenerators;

    public List<TypeClassGenerator> findForType(TypeName type) {
        return typeClassGenerators.stream()
                .filter(gen -> gen.support(type))
                .toList();
    }

    public List<SchemaClassGenerator> findForSchema(JsonNode schema) {
        return schemaClassGenerators.stream()
                .filter(gen -> gen.support(schema))
                .toList();
    }

}
