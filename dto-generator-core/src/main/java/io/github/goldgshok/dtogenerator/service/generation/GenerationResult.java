package io.github.goldgshok.dtogenerator.service.generation;

import com.palantir.javapoet.TypeSpec;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerationResult {

    private List<TypeSpec> typeSpecs;
    private List<GenerationTask> tasks;

}
