package io.github.goldgshok.dtogenerator.service.generation.support;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.palantir.javapoet.AnnotationSpec;
import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.CodeBlock;
import com.palantir.javapoet.FieldSpec;
import com.palantir.javapoet.MethodSpec;
import com.palantir.javapoet.ParameterizedTypeName;
import com.palantir.javapoet.TypeName;
import com.palantir.javapoet.TypeSpec;
import jakarta.annotation.Nonnull;
import lombok.RequiredArgsConstructor;

import javax.lang.model.element.Modifier;

@RequiredArgsConstructor
public class LocalDateTimeDeserializerGenerator implements TypeClassGenerator {

    @Override
    public boolean support(@Nonnull TypeName type) {
        return type.equals(ClassName.get("java.time", "LocalDateTime"));
    }

    @Override
    public TypeSpec generate() {
        var jsonParser = ClassName.get("com.fasterxml.jackson.core", "JsonParser");
        var ctxt = ClassName.get("com.fasterxml.jackson.databind", "DeserializationContext");
        var ioException = ClassName.get("java.io", "IOException");
        var jsonDeserializer = ClassName.get("com.fasterxml.jackson.databind", "JsonDeserializer");
        var localDateTime = ClassName.get("java.time", "LocalDateTime");
        var dateTimeFormatter = ClassName.get("java.time.format", "DateTimeFormatter");
        var dateTimeParseException = ClassName.get("java.time.format", "DateTimeParseException");
        var jsonToken = ClassName.get("com.fasterxml.jackson.core", "JsonToken");
        var list = ClassName.get("java.util", "List");

        var formatters = FieldSpec.builder(
                        ParameterizedTypeName.get(list, dateTimeFormatter),
                        "FORMATTERS",
                        Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL
                )
                .initializer(CodeBlock.builder()
                        .add("$T.of(\n", list)
                        .add("    $T.ISO_LOCAL_DATE_TIME,\n", dateTimeFormatter)
                        .add("    $T.ofPattern($S),\n", dateTimeFormatter, "yyyy-MM-dd H:mm:ss")
                        .add("    $T.ofPattern($S),\n", dateTimeFormatter, "d.M.yyyy H:mm:ss")
                        .add("    $T.ofPattern($S)\n", dateTimeFormatter, "d.M.yyyy H:mm")
                        .add(")")
                        .build())
                .build();

        var deserialize = MethodSpec.methodBuilder("deserialize")
                .addAnnotation(ClassName.bestGuess("Override"))
                .addModifiers(Modifier.PUBLIC)
                .returns(localDateTime)
                .addParameter(jsonParser, "p")
                .addParameter(ctxt, "ctxt")
                .addException(ioException)
                .addCode("""
                                if (p.getCurrentToken() == $T.START_ARRAY) {
                                    var year = p.nextIntValue(-1);
                                    var month = p.nextIntValue(-1);
                                    var day = p.nextIntValue(-1);
                                    var hour = p.nextIntValue(0);
                                    var minute = p.nextIntValue(0);
                                    var second = p.nextIntValue(0);
                                    p.nextToken();
                                    return $T.of(year, month, day, hour, minute, second);
                                }
                                
                                var value = p.getText().trim();
                                if (value.isEmpty()) {
                                    return null;
                                }
                                
                                for (var f : FORMATTERS) {
                                    try {
                                        return $T.parse(value, f);
                                    } catch ($T ignored) {}
                                }
                                
                                throw new $T("Unsupported date format: " + value);
                                """,
                        jsonToken,
                        localDateTime,
                        localDateTime,
                        dateTimeParseException,
                        ioException
                )
                .build();

        return TypeSpec.classBuilder("MultiFormatLocalDateTimeDeserializer")
                .superclass(ParameterizedTypeName.get(jsonDeserializer, localDateTime))
                .addModifiers(Modifier.PUBLIC)
                .addField(formatters)
                .addMethod(deserialize)
                .build();
    }

    @Override
    public AnnotationSpec getAnnotationSpec() {
        return AnnotationSpec.builder(JsonDeserialize.class)
                .addMember("using", "$T.class", ClassName.bestGuess("MultiFormatLocalDateTimeDeserializer"))
                .build();
    }
}
