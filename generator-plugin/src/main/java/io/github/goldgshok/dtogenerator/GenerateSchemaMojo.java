package io.github.goldgshok.dtogenerator;

import io.github.goldgshok.dtogenerator.config.GeneratorProperties;
import io.github.goldgshok.dtogenerator.service.GeneratorService;
import io.github.goldgshok.dtogenerator.service.JavaFileWriter;
import io.github.goldgshok.dtogenerator.service.SchemaLoader;
import io.github.goldgshok.dtogenerator.service.SchemaResolver;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalDateDeserializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalDateTimeDeserializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalizedStringDeserializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.LocalizedStringSerializerGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.SupportRegistry;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import lombok.Setter;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;

import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import java.io.File;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

@Mojo(name = "generate-dto", defaultPhase = org.apache.maven.plugins.annotations.LifecyclePhase.GENERATE_SOURCES)
public class GenerateSchemaMojo extends AbstractMojo {

    @Setter
    @Parameter(property = "configFile", required = true)
    private File configFile;

    @Override
    public void execute() throws MojoExecutionException {
        try {
            var objectMapper = createObjectMapper();
            var generatorProperties = getGeneratorProperties();
            // HTTP/2 (the JDK client default) upgrades plain-text connections to h2c; some
            // registry load balancers answer the upgrade request with a 400 and a never
            // terminated chunked body, which makes the client hang forever (the request
            // timeout never fires on this path). Plain HTTP/1.1 avoids the upgrade at all.
            var httpClient = HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();
            var schemaLoader = new SchemaLoader(objectMapper, httpClient);
            var supportRegistry = getSupportRegistry();
            var schemaResolver = new SchemaResolver(supportRegistry);
            var javaFileWriter = new JavaFileWriter();

            var generatorService = new GeneratorService(generatorProperties,
                    schemaLoader,
                    schemaResolver,
                    javaFileWriter);

            generatorService.generate();
        } catch (Exception e) {
            throw new MojoExecutionException("Failed to generate DTOs", e);
        }
    }

    private GeneratorProperties getGeneratorProperties() {
        try {
            var mapper = new ObjectMapper(new YAMLFactory());
            mapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
            mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            mapper.setPropertyNamingStrategy(PropertyNamingStrategies.KEBAB_CASE);
            var rootNode = mapper.readTree(configFile);
            var dtoNode = rootNode.path("dto-generator");
            return mapper.treeToValue(dtoNode, GeneratorProperties.class);
        } catch (Exception e) {
            getLog().error("Failed to load generator properties", e);
            throw new RuntimeException(e);
        }
    }

    private SupportRegistry getSupportRegistry() {
        var localDateDeserializerGenerator = new LocalDateDeserializerGenerator();
        var localDateTimeDeserializerGenerator = new LocalDateTimeDeserializerGenerator();
        var localizedStringSerializerGenerator = new LocalizedStringSerializerGenerator();
        var localizedStringDeserializerGenerator = new LocalizedStringDeserializerGenerator();

        return new SupportRegistry(List.of(localDateDeserializerGenerator, localDateTimeDeserializerGenerator),
                List.of(localizedStringSerializerGenerator, localizedStringDeserializerGenerator));
    }

    private ObjectMapper createObjectMapper() {
        var objectMapper = new ObjectMapper();
        objectMapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        return objectMapper;
    }
}
