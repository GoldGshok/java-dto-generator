package io.github.goldgshok.dtogenerator.service.generation.support;

import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.ParameterizedTypeName;
import com.palantir.javapoet.TypeName;
import jakarta.annotation.Nonnull;
import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Parses a textual java type — primitive, simple, nested or generic — into a {@link TypeName}.
 */
@UtilityClass
public class TypeNameParser {

    private static final Map<String, TypeName> PRIMITIVE_TYPES = Map.of(
            "boolean", TypeName.get(boolean.class),
            "byte", TypeName.get(byte.class),
            "short", TypeName.get(short.class),
            "int", TypeName.get(int.class),
            "long", TypeName.get(long.class),
            "char", TypeName.get(char.class),
            "float", TypeName.get(float.class),
            "double", TypeName.get(double.class),
            "void", TypeName.get(void.class));

    /**
     * Parses a textual java type, possibly parameterized, into a {@link TypeName}.
     *
     * @param rawType type source, e.g. {@code java.util.List<java.lang.Integer>} or {@code int}
     * @param context field path, included in error messages
     * @throws IllegalStateException if the type is invalid
     */
    @Nonnull
    public TypeName parse(@Nonnull String rawType, @Nonnull String context) {
        return parseAsFieldType(rawType, context);
    }

    @Nonnull
    private TypeName parseAsFieldType(@Nonnull String rawType, @Nonnull String context) {
        var primitiveType = PRIMITIVE_TYPES.get(rawType.trim());
        return primitiveType != null ? primitiveType : parseAsTypeArgument(rawType, context);
    }

    @Nonnull
    private TypeName parseAsTypeArgument(@Nonnull String rawType, @Nonnull String context) {
        var type = rawType.trim();
        if (PRIMITIVE_TYPES.containsKey(type)) {
            throw invalid(type, context);
        }
        checkBracketsBalanced(type, context);
        var openIndex = type.indexOf('<');
        if (openIndex < 0) {
            return toClassName(type, context);
        }
        var base = toClassName(type.substring(0, openIndex).trim(), context);
        var typeArguments = type.substring(openIndex + 1, type.length() - 1);
        if (typeArguments.isBlank()) {
            return base;
        }
        var arguments = splitTypeArguments(typeArguments, context).stream()
                .map(argument -> parseAsTypeArgument(argument, context))
                .toArray(TypeName[]::new);
        return ParameterizedTypeName.get(base, arguments);
    }

    @Nonnull
    private ClassName toClassName(@Nonnull String name, @Nonnull String context) {
        if (!isClassName(name)) {
            throw invalid(name, context);
        }
        try {
            return ClassName.bestGuess(name);
        } catch (IllegalArgumentException _) {
            throw invalid(name, context);
        }
    }

    private void checkBracketsBalanced(@Nonnull String type, @Nonnull String context) {
        var depth = 0;
        for (var i = 0; i < type.length(); i++) {
            var c = type.charAt(i);
            if (c == '<') {
                depth++;
            } else if (c == '>') {
                depth--;
            }
            if (depth < 0) {
                throw invalid(type, context);
            }
        }
        if (depth != 0) {
            throw invalid(type, context);
        }
    }

    @Nonnull
    private List<String> splitTypeArguments(@Nonnull String typeArguments, @Nonnull String context) {
        var result = new ArrayList<String>();
        var current = new StringBuilder();
        var depth = 0;
        for (var i = 0; i < typeArguments.length(); i++) {
            var c = typeArguments.charAt(i);
            if (c == '<') {
                depth++;
            } else if (c == '>') {
                depth--;
                if (depth < 0) {
                    throw invalid(typeArguments, context);
                }
            }
            if (c == ',' && depth == 0) {
                result.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        result.add(current.toString().trim());
        if (result.stream().anyMatch(String::isBlank)) {
            throw invalid(typeArguments, context);
        }
        return result;
    }

    private boolean isClassName(@Nonnull String name) {
        if (name.isEmpty()) {
            return false;
        }
        for (var segment : name.split("\\.", -1)) {
            if (segment.isEmpty() || !Character.isJavaIdentifierStart(segment.charAt(0))) {
                return false;
            }
            for (var i = 1; i < segment.length(); i++) {
                if (!Character.isJavaIdentifierPart(segment.charAt(i))) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nonnull
    private IllegalStateException invalid(@Nonnull String value, @Nonnull String context) {
        return new IllegalStateException("Invalid java type '" + value + "' for field '" + context + "'");
    }
}
