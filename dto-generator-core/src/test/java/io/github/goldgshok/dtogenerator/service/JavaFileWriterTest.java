package io.github.goldgshok.dtogenerator.service;

import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.FieldSpec;
import com.palantir.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import javax.lang.model.element.Modifier;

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

    @Test
    void write_javaLangFieldType_noRedundantImport() throws IOException {
        // Given
        var field = FieldSpec.builder(ClassName.get("java.lang", "Boolean"), "flag", Modifier.PRIVATE).build();
        var typeSpec = TypeSpec.classBuilder("LangTestClass")
                .addField(field)
                .build();
        var outputDir = "target/test-output";
        // When
        javaFileWriter.write(typeSpec, "com.example", outputDir);
        // Then
        var file = Path.of(outputDir, "com", "example", "LangTestClass.java");
        var content = Files.readString(file);
        assertFalse(content.contains("import java.lang.Boolean;"), "java.lang types must not be imported");
        assertTrue(content.contains("private Boolean flag;"), "field should keep its type");
        Files.delete(file);
    }
}