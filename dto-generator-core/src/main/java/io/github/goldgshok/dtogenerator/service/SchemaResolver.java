package io.github.goldgshok.dtogenerator.service;

import io.github.goldgshok.dtogenerator.model.GenerationContext;
import io.github.goldgshok.dtogenerator.service.generation.TypeSpecGenerator;
import io.github.goldgshok.dtogenerator.service.generation.GenerationTask;
import io.github.goldgshok.dtogenerator.service.generation.support.SupportRegistry;
import io.github.goldgshok.dtogenerator.service.generation.support.TypeResolver;
import io.github.goldgshok.dtogenerator.util.NameUtils;
import com.palantir.javapoet.TypeSpec;
import jakarta.annotation.Nonnull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;

@Slf4j
@RequiredArgsConstructor
public class SchemaResolver {

    private final SupportRegistry supportRegistry;

    @Nonnull
    public Collection<TypeSpec> generate(@Nonnull GenerationContext context) {
        var typeResolver = new TypeResolver(context);
        var specGenerator = new TypeSpecGenerator(supportRegistry, typeResolver, context.getBasePackage());

        var result = new HashSet<TypeSpec>();
        var queue = new ArrayDeque<GenerationTask>();
        var visited = new HashSet<String>();

        for (var componentName : context.getComponentSchemas()) {
            var schema = context.getAllSchemas().get(componentName);
            if (schema == null) {
                log.warn("Schema {} not found", componentName);
                continue;
            }
            var className = NameUtils.getClassName(componentName);
            queue.add(new GenerationTask(className, className, schema, context.getBaseInterface()));
        }

        while (!queue.isEmpty()) {
            var task = queue.poll();
            if (!visited.add(task.getClassName())) {
                continue;
            }
            var generationResult = specGenerator.generate(task);
            result.addAll(generationResult.getTypeSpecs());
            queue.addAll(generationResult.getTasks());
        }

        return result;
    }

}
