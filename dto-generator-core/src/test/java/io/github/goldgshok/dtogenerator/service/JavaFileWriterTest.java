package io.github.goldgshok.dtogenerator.service;

import com.palantir.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class JavaFileWriterTest {

    private final JavaFileWriter javaFileWriter = new JavaFileWriter();

    @Test
    void write_shouldCallJavaFileWriteTo_withDefaultPath() throws IOException {
        // Given
        var typeSpec = TypeSpec.classBuilder("TestClass").build();
        var outputPackage = "com.example";
        var outputDir = "target/test-output";
        // When
        javaFileWriter.write(typeSpec, outputPackage, outputDir);
        // Then
        var expectedFile = Path.of(outputDir, "com", "example", "TestClass.java");
        assertTrue(Files.exists(expectedFile), "Java file should be created");
        Files.delete(expectedFile);
    }
}