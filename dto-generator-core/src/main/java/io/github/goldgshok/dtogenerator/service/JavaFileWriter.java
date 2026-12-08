package io.github.goldgshok.dtogenerator.service;

import io.github.goldgshok.dtogenerator.exception.WriteJavaFileException;
import com.palantir.javapoet.JavaFile;
import com.palantir.javapoet.TypeSpec;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Paths;

@Slf4j
public class JavaFileWriter {

    private static final String DEFAULT_OUTPUT_DIR = "src/main/java";

    public void write(@Nonnull TypeSpec typeSpec, @Nonnull String outputPackage, @Nullable String outputDir) {
        try {
            var path = outputDir == null ? Paths.get(DEFAULT_OUTPUT_DIR) : Paths.get(outputDir);
            var javaFile = JavaFile.builder(outputPackage, typeSpec)
                    .skipJavaLangImports(true)
                    .indent("    ")
                    .build();
            javaFile.writeTo(path);
        } catch (IOException e) {
            log.error("Error writing java file", e);
            throw new WriteJavaFileException(e);
        }
    }

}
