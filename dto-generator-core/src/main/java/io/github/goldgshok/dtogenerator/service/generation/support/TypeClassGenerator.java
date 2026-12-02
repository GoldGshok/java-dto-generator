package io.github.goldgshok.dtogenerator.service.generation.support;

import com.palantir.javapoet.AnnotationSpec;
import com.palantir.javapoet.TypeName;
import com.palantir.javapoet.TypeSpec;
import jakarta.annotation.Nonnull;

public interface TypeClassGenerator {

    boolean support(@Nonnull TypeName type);
    TypeSpec generate();
    AnnotationSpec getAnnotationSpec();

}
