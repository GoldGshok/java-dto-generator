package io.github.goldgshok.dtogenerator.service.generation;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerationTask {

    private String className;
    private String classPath;
    private JsonNode schema;
    private String baseInterface;

}
