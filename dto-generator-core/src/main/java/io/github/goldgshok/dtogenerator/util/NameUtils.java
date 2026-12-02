package io.github.goldgshok.dtogenerator.util;

import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import lombok.experimental.UtilityClass;

@UtilityClass
public class NameUtils {

    @Nonnull
    public String toCamelCase(@Nonnull String name) {
        var parts = name.split("_");
        var sb = new StringBuilder(parts[0]);
        for (var i = 1; i < parts.length; i++) {
            if (!parts[i].isEmpty()) {
                sb.append(Character.toUpperCase(parts[i].charAt(0)))
                        .append(parts[i], 1, parts[i].length());
            }
        }
        return sb.toString();
    }

    @Nullable
    public String capitalize(@Nullable String name) {
        if (name == null || name.isEmpty()) {
            return name;
        }
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    @Nonnull
    public String getClassName(@Nonnull String classPath) {
        return classPath.contains(".")
                ? classPath.substring(classPath.lastIndexOf('.') + 1)
                : classPath;
    }
}
