package io.github.goldgshok.dtogenerator.service.generation.support;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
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
import java.util.Map;

@RequiredArgsConstructor
public class LocalizedStringDeserializerGenerator implements SchemaClassGenerator {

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
        return TypeSpec.classBuilder("LocalizedStringDeserializer")
                .superclass(ParameterizedTypeName.get(
                        ClassName.get(JsonDeserializer.class),
                        ClassName.get(packageName, superclassName)))
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addMethod(MethodSpec.methodBuilder("deserialize")
                        .addAnnotation(ClassName.bestGuess("Override"))
                        .addModifiers(Modifier.PUBLIC)
                        .returns(ClassName.get(packageName, superclassName))
                        .addParameter(JsonParser.class, "jsonParser")
                        .addParameter(DeserializationContext.class, "deserializationContext")
                        .addException(IOException.class)
                        .addCode(
                                """
                                $T<$T<String, String>> typeRef = new $T<>() {};
                                var localizedString = new $T();
                                localizedString.setStrings(jsonParser.readValueAs(typeRef));
                                return localizedString;
                                """,
                                TypeReference.class,
                                Map.class,
                                TypeReference.class,
                                ClassName.get(packageName, superclassName)
                        )
                        .build())
                .build();
    }

    @Override
    public AnnotationSpec getAnnotationSpec() {
        return AnnotationSpec.builder(JsonDeserialize.class)
                .addMember("using", "$T.class", ClassName.bestGuess("LocalizedStringDeserializer"))
                .build();
    }
}
