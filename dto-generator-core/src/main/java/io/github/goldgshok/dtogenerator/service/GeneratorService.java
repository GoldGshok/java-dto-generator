package io.github.goldgshok.dtogenerator.service;

import io.github.goldgshok.dtogenerator.config.GeneratorProperties;
import io.github.goldgshok.dtogenerator.model.GenerationContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
public class GeneratorService {

    private final GeneratorProperties generatorProperties;
    private final SchemaLoader schemaLoader;
    private final SchemaResolver schemaResolver;
    private final JavaFileWriter javaFileWriter;

    public void generate() {
        for (var target : generatorProperties.getTargets()) {
            try {
                var schema = schemaLoader.load(target.getUrl());
                var context = GenerationContext.of(schema, target);
                if (context != null) {
                    var typeSpecs = schemaResolver.generate(context);
                    typeSpecs.forEach(typeSpec -> javaFileWriter.write(typeSpec, target.getOutputPackage(),
                            generatorProperties.getOutputDir()));
                }
            } catch (Exception e) {
                log.error("Can't generate schema for {}, {}", target.getUrl(), target.getOutputPackage(), e);
            }
        }
    }
}
