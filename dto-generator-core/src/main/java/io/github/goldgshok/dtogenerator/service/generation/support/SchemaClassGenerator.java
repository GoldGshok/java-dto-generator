package io.github.goldgshok.dtogenerator.service.generation.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.palantir.javapoet.AnnotationSpec;
import com.palantir.javapoet.TypeSpec;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

public interface SchemaClassGenerator {

    boolean support(@Nonnull JsonNode field);
    TypeSpec generate(@Nonnull String packageName, @Nullable String superClassName);
    AnnotationSpec getAnnotationSpec();

}
