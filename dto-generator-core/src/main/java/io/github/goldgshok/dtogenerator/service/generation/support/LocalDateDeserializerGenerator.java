package io.github.goldgshok.dtogenerator.service.generation.support;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.palantir.javapoet.AnnotationSpec;
import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.FieldSpec;
import com.palantir.javapoet.MethodSpec;
import com.palantir.javapoet.ParameterizedTypeName;
import com.palantir.javapoet.TypeName;
import com.palantir.javapoet.TypeSpec;
import jakarta.annotation.Nonnull;
import lombok.RequiredArgsConstructor;

import javax.lang.model.element.Modifier;

@RequiredArgsConstructor
public class LocalDateDeserializerGenerator implements TypeClassGenerator {

    @Override
    public boolean support(@Nonnull TypeName type) {
        return type.equals(ClassName.get("java.time", "LocalDate"));
    }

    @Override
    public TypeSpec generate() {
        var jsonParser = ClassName.get("com.fasterxml.jackson.core", "JsonParser");
        var ctxt = ClassName.get("com.fasterxml.jackson.databind", "DeserializationContext");
        var ioException = ClassName.get("java.io", "IOException");
        var jsonDeserializer = ClassName.get("com.fasterxml.jackson.databind", "JsonDeserializer");
        var localDate = ClassName.get("java.time", "LocalDate");
        var dateTimeFormatter = ClassName.get("java.time.format", "DateTimeFormatter");
        var dateTimeParseException = ClassName.get("java.time.format", "DateTimeParseException");
        var jsonToken = ClassName.get("com.fasterxml.jackson.core", "JsonToken");

        var iso = FieldSpec.builder(dateTimeFormatter, "ISO", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .initializer("$T.ISO_LOCAL_DATE", dateTimeFormatter)
                .build();

        var dot = FieldSpec.builder(dateTimeFormatter, "DOT", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .initializer("$T.ofPattern($S)", dateTimeFormatter, "dd.MM.yyyy")
                .build();

        var deserialize = MethodSpec.methodBuilder("deserialize")
                .addAnnotation(ClassName.bestGuess("Override"))
                .addModifiers(Modifier.PUBLIC)
                .returns(localDate)
                .addParameter(jsonParser, "p")
                .addParameter(ctxt, "ctxt")
                .addException(ioException)
                .addCode("""
                if (p.getCurrentToken() == $T.START_ARRAY) {
                    var year = p.nextIntValue(-1);
                    var month = p.nextIntValue(-1);
                    var day = p.nextIntValue(-1);
                    p.nextToken();
                    return $T.of(year, month, day);
                }

                var value = p.getText().trim();
                if (value.isEmpty()) {
                    return null;
                }

                try {
                    return $T.parse(value, ISO);
                } catch ($T e) {
                    return $T.parse(value, DOT);
                }
                """,
                        jsonToken,
                        localDate,
                        localDate,
                        dateTimeParseException,
                        localDate
                )
                .build();

        return TypeSpec.classBuilder("MultiFormatLocalDateDeserializer")
                .superclass(ParameterizedTypeName.get(jsonDeserializer, localDate))
                .addModifiers(Modifier.PUBLIC)
                .addField(iso)
                .addField(dot)
                .addMethod(deserialize)
                .build();
    }

    @Override
    public AnnotationSpec getAnnotationSpec() {
        return AnnotationSpec.builder(JsonDeserialize.class)
                .addMember("using", "$T.class", ClassName.bestGuess("MultiFormatLocalDateDeserializer"))
                .build();
    }
}
