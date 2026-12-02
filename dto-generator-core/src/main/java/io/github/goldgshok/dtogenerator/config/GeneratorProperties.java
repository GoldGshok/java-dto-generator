package io.github.goldgshok.dtogenerator.config;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
public class GeneratorProperties {

    private String outputDir;
    private List<SchemaTarget> targets;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SchemaTarget {
        private String url;
        private String outputPackage;
        private String baseInterface;
        private Map<String, String> typeOverrides = new HashMap<>();
        private List<String> componentSchemas;
    }

}
