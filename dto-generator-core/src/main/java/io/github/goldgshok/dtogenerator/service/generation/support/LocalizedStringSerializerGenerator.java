package io.github.goldgshok.dtogenerator.service.generation.support;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.palantir.javapoet.AnnotationSpec;
import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.MethodSpec;
import com.palantir.javapoet.ParameterizedTypeName;
import com.palantir.javapoet.TypeSpec;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;

import javax.lang.model.element.Modifier;
import java.io.IOException;

@RequiredArgsConstructor
public class LocalizedStringSerializerGenerator implements SchemaClassGenerator {

    @Override
    public boolean support(@Nonnull JsonNode field) {
        if (!field.has("type") || !"object".equals(field.get("type").asText())) {
            return false;
        }
        var properties = field.get("properties");
        return properties != null && properties.has("strings") && "object".equals(properties.get("strings").get("type").asText());
    }

    @Override
    public TypeSpec generate(@Nonnull String packageName, @Nullable String superclassName) {
        return TypeSpec.classBuilder("LocalizedStringSerializer")
                .superclass(ParameterizedTypeName.get(
                        ClassName.get(JsonSerializer.class),
                        ClassName.get(packageName, superclassName)))
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addMethod(MethodSpec.methodBuilder("serialize")
                        .addAnnotation(ClassName.bestGuess("Override"))
                        .addModifiers(Modifier.PUBLIC)
                        .addParameter(ClassName.get(packageName, superclassName), "localizedString")
                        .addParameter(JsonGenerator.class, "jsonGenerator")
                        .addParameter(SerializerProvider.class, "serializerProvider")
                        .addException(IOException.class)
                        .addCode("jsonGenerator.writeObject(localizedString.getStrings());")
                        .build())
                .build();
    }

    @Override
    public AnnotationSpec getAnnotationSpec() {
        return AnnotationSpec.builder(JsonSerialize.class)
                .addMember("using", "$T.class", ClassName.bestGuess("LocalizedStringSerializer"))
                .build();
    }
}
