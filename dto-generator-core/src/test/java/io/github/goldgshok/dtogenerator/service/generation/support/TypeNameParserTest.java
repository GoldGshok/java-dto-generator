package io.github.goldgshok.dtogenerator.service.generation.support;

import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.ParameterizedTypeName;
import com.palantir.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TypeNameParserTest {

    private static final String CONTEXT = "SomeDto.field";

    @Test
    void parse_fqcn_returnsClassName() {
        // When
        var result = TypeNameParser.parse("java.util.UUID", CONTEXT);
        // Then
        assertEquals(ClassName.get("java.util", "UUID"), result);
    }

    @Test
    void parse_simpleName_returnsClassName() {
        // When
        var result = TypeNameParser.parse("String", CONTEXT);
        // Then
        assertEquals(ClassName.bestGuess("String"), result);
    }

    @Test
    void parse_nestedClass_returnsClassName() {
        // When
        var result = TypeNameParser.parse("java.util.Map.Entry", CONTEXT);
        // Then
        assertEquals(ClassName.bestGuess("java.util.Map.Entry"), result);
    }

    @Test
    void parse_spacesAroundType_ignored() {
        // When
        var result = TypeNameParser.parse("  java.util.UUID  ", CONTEXT);
        // Then
        assertEquals(ClassName.get("java.util", "UUID"), result);
    }

    @Test
    void parse_parameterizedType_returnsParameterizedTypeName() {
        // When
        var result = TypeNameParser.parse("java.util.List<java.lang.Integer>", CONTEXT);
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "List"),
                ClassName.get("java.lang", "Integer"));
        assertEquals(expectedType, result);
    }

    @Test
    void parse_multipleTypeArguments_parsed() {
        // When
        var result = TypeNameParser.parse("java.util.Map<java.lang.String, java.lang.Integer>", CONTEXT);
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "Map"),
                ClassName.get("java.lang", "String"),
                ClassName.get("java.lang", "Integer"));
        assertEquals(expectedType, result);
    }

    @Test
    void parse_nestedGenericTypes_parsed() {
        // When
        var result = TypeNameParser.parse(
                "java.util.Map<java.lang.String, java.util.List<java.lang.Integer>>", CONTEXT);
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "Map"),
                ClassName.get("java.lang", "String"),
                ParameterizedTypeName.get(
                        ClassName.get("java.util", "List"),
                        ClassName.get("java.lang", "Integer")));
        assertEquals(expectedType, result);
    }

    @Test
    void parse_spacesInsideGenerics_ignored() {
        // When
        var result = TypeNameParser.parse("java.util.Map< java.lang.String ,  java.lang.Integer >", CONTEXT);
        // Then
        var expectedType = ParameterizedTypeName.get(
                ClassName.get("java.util", "Map"),
                ClassName.get("java.lang", "String"),
                ClassName.get("java.lang", "Integer"));
        assertEquals(expectedType, result);
    }

    @Test
    void parse_emptyTypeArguments_returnsRawClass() {
        // When
        var result = TypeNameParser.parse("java.util.List<>", CONTEXT);
        // Then
        assertEquals(ClassName.get("java.util", "List"), result);
    }

    @Test
    void parse_missingClosingBracket_throwsIllegalStateException() {
        // When / Then
        var exception = assertThrows(IllegalStateException.class,
                () -> TypeNameParser.parse("java.util.List<java.lang.Integer", CONTEXT));
        assertTrue(exception.getMessage().contains("java.util.List<java.lang.Integer"));
        assertTrue(exception.getMessage().contains(CONTEXT));
    }

    @Test
    void parse_extraClosingBracket_throwsIllegalStateException() {
        // When / Then
        assertThrows(IllegalStateException.class,
                () -> TypeNameParser.parse("java.util.List<java.lang.Integer>>", CONTEXT));
    }

    @Test
    void parse_symbolsAfterClosingBracket_throwsIllegalStateException() {
        // When / Then
        assertThrows(IllegalStateException.class,
                () -> TypeNameParser.parse("java.util.List<java.lang.Integer>extra", CONTEXT));
    }

    @Test
    void parse_blankTypeArgument_throwsIllegalStateException() {
        // When / Then
        assertThrows(IllegalStateException.class,
                () -> TypeNameParser.parse("java.util.Map<java.lang.String,>", CONTEXT));
    }

    @Test
    void parse_missingBaseClass_throwsIllegalStateException() {
        // When / Then
        assertThrows(IllegalStateException.class,
                () -> TypeNameParser.parse("<java.lang.String>", CONTEXT));
    }

    @Test
    void parse_classNameWithWhitespace_throwsIllegalStateException() {
        // When / Then
        assertThrows(IllegalStateException.class,
                () -> TypeNameParser.parse("java.util.List<In teger>", CONTEXT));
    }

    @Test
    void parse_primitiveInt_returnsPrimitiveTypeName() {
        // When
        var result = TypeNameParser.parse("int", CONTEXT);
        // Then
        assertEquals(TypeName.get(int.class), result);
    }

    @Test
    void parse_primitiveBoolean_returnsPrimitiveTypeName() {
        // When
        var result = TypeNameParser.parse("boolean", CONTEXT);
        // Then
        assertEquals(TypeName.get(boolean.class), result);
    }

    @Test
    void parse_primitiveAsTypeArgument_throwsIllegalStateException() {
        // Given: a primitive cannot be a generic type argument — List<int> is not valid Java
        // When / Then
        assertThrows(IllegalStateException.class,
                () -> TypeNameParser.parse("java.util.List<int>", CONTEXT));
    }

    @Test
    void parse_blankType_throwsIllegalStateException() {
        // When / Then
        assertThrows(IllegalStateException.class,
                () -> TypeNameParser.parse("   ", CONTEXT));
    }
}
