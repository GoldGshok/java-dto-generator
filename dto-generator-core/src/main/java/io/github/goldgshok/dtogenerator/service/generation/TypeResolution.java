package io.github.goldgshok.dtogenerator.service.generation;

import com.palantir.javapoet.TypeName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TypeResolution {

    private TypeName type;
    private List<GenerationTask> tasks;

}
