package io.github.goldgshok.dtogenerator.service.generation;

import io.github.goldgshok.dtogenerator.service.generation.support.SchemaClassGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.SupportRegistry;
import io.github.goldgshok.dtogenerator.service.generation.support.TypeClassGenerator;
import io.github.goldgshok.dtogenerator.service.generation.support.TypeResolver;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.palantir.javapoet.AnnotationSpec;
import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.TypeSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.lang.model.element.Modifier;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TypeSpecGeneratorTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final String BASE_PACKAGE = "com.example";

    @Mock
    private SupportRegistry supportRegistry;
    @Mock
    private TypeResolver typeResolver;

    private TypeSpecGenerator specGenerator;

    @BeforeEach
    void setUp() {
        specGenerator = new TypeSpecGenerator(supportRegistry, typeResolver, BASE_PACKAGE);
    }

    @Test
    void generate_enumWithTwoValues_returnsEnumTypeSpec() {
        // Given
        var schema = objectMapper.createObjectNode();
        var enumValues = schema.putArray("enum");
        enumValues.add("VALUE_ONE").add("VALUE_TWO");
        var task = GenerationTask.builder()
                .className("MyStatus")
                .classPath("some.path.MyStatus")
                .schema(schema)
                .build();

        // When
        var result = specGenerator.generate(task);

        // Then
        var typeSpecs = result.getTypeSpecs();
        assertEquals(1, typeSpecs.size());

        var enumSpec = typeSpecs.get(0);
        assertEquals("MyStatus", enumSpec.name());
        assertTrue(enumSpec.annotations().isEmpty(), "enum should not have lombok annotations");
        var enumConstants = enumSpec.enumConstants();
        assertNotNull(enumConstants);
        assertTrue(enumConstants.containsKey("VALUE_ONE"));
        assertTrue(enumConstants.containsKey("VALUE_TWO"));
        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void generate_enumWithDescription_includesJavadoc() {
        // Given
        var schema = objectMapper.createObjectNode();
        schema.put("description", "Status enum description");
        var enumValues = schema.putArray("enum");
        enumValues.add("ACTIVE").add("INACTIVE");
        var task = GenerationTask.builder()
                .className("StatusEnum")
                .schema(schema)
                .build();

        // When
        var result = specGenerator.generate(task);

        // Then
        var enumSpec = result.getTypeSpecs().get(0);
        var javadoc = enumSpec.javadoc();
        assertNotNull(javadoc);
        assertTrue(javadoc.toString().contains("Status enum description"));
    }

    @Test
    void generate_enumWithSpecialChars_normalizesConstantName() {
        // Given
        var schema = objectMapper.createObjectNode();
        var enumValues = schema.putArray("enum");
        enumValues.add("hello-world").add("test value!");
        var task = GenerationTask.builder()
                .className("SpecialEnum")
                .schema(schema)
                .build();

        // When
        var result = specGenerator.generate(task);

        // Then
        var enumSpec = result.getTypeSpecs().get(0);
        var constants = enumSpec.enumConstants();
        assertTrue(constants.containsKey("HELLO_WORLD"));
        assertTrue(constants.containsKey("TEST_VALUE_"));
    }

    @Test
    void generate_classWithoutFields_returnsClassWithAnnotations() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        var task = GenerationTask.builder()
                .className("EmptyDto")
                .classPath("EmptyDto")
                .schema(schema)
                .build();

        // When
        var result = specGenerator.generate(task);

        // Then
        var typeSpecs = result.getTypeSpecs();
        assertEquals(1, typeSpecs.size());

        var classSpec = typeSpecs.get(0);
        assertEquals("EmptyDto", classSpec.name());
        assertTrue(classSpec.modifiers().contains(Modifier.PUBLIC));

        // Check lombok annotations
        assertTrue(hasAnnotation(classSpec, "lombok", "Data"));
        assertTrue(hasAnnotation(classSpec, "lombok", "Builder"));
        assertTrue(hasAnnotation(classSpec, "lombok", "NoArgsConstructor"));
        assertTrue(hasAnnotation(classSpec, "lombok", "AllArgsConstructor"));

        // Jackson annotations
        assertTrue(hasAnnotation(classSpec, "com.fasterxml.jackson.annotation", "JsonInclude"));
        assertTrue(hasAnnotation(classSpec, "com.fasterxml.jackson.annotation", "JsonIgnoreProperties"));

        // Default serialization annotations when no SchemaClassGenerator
        assertTrue(hasAnnotation(classSpec, "com.fasterxml.jackson.databind.annotation", "JsonSerialize"));
        assertTrue(hasAnnotation(classSpec, "com.fasterxml.jackson.databind.annotation", "JsonDeserialize"));

        assertTrue(result.getTasks().isEmpty());
    }

    @Test
    void generate_classWithBaseInterface_addsSuperinterface() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        var task = GenerationTask.builder()
                .className("DtoWithInterface")
                .schema(schema)
                .baseInterface("com.example.IBaseInterface")
                .build();

        // When
        var result = specGenerator.generate(task);

        // Then
        var classSpec = result.getTypeSpecs().get(0);
        var superinterfaces = classSpec.superinterfaces();
        assertEquals(1, superinterfaces.size());
        assertTrue(superinterfaces.contains(ClassName.bestGuess("com.example.IBaseInterface")));
    }

    @Test
    void generate_classWithDeprecated_addsDeprecatedAnnotation() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object")
                .put("deprecated", true);
        var task = GenerationTask.builder()
                .className("DeprecatedDto")
                .schema(schema)
                .build();

        // When
        var result = specGenerator.generate(task);

        // Then
        var classSpec = result.getTypeSpecs().get(0);
        assertTrue(hasAnnotationBestGuess(classSpec, "Deprecated"));
    }

    @Test
    void generate_classWithDescription_includesJavadoc() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object")
                .put("description", "A sample DTO description");
        var task = GenerationTask.builder()
                .className("DescribedDto")
                .schema(schema)
                .build();

        // When
        var result = specGenerator.generate(task);

        // Then
        var classSpec = result.getTypeSpecs().get(0);
        var javadoc = classSpec.javadoc();
        assertNotNull(javadoc);
        assertTrue(javadoc.toString().contains("A sample DTO description"));
    }

    @Test
    void generate_classWithFields_includesFields() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        var properties = schema.putObject("properties");
        properties.putObject("name").put("type", "string");
        properties.putObject("age").put("type", "integer");

        var task = GenerationTask.builder()
                .className("PersonDto")
                .classPath("PersonDto")
                .schema(schema)
                .build();

        when(typeResolver.resolveType(any(JsonNode.class), eq("name"), eq("PersonDto.name"), eq("PersonDtoName")))
                .thenReturn(new TypeResolution(ClassName.bestGuess("String"), List.of()));
        when(typeResolver.resolveType(any(JsonNode.class), eq("age"), eq("PersonDto.age"), eq("PersonDtoAge")))
                .thenReturn(new TypeResolution(ClassName.bestGuess("Integer"), List.of()));

        // When
        var result = specGenerator.generate(task);

        // Then
        var classSpec = result.getTypeSpecs().get(result.getTypeSpecs().size() - 1);
        assertEquals(2, classSpec.fieldSpecs().size());

        var nameField = classSpec.fieldSpecs().get(0);
        assertEquals("name", nameField.name());
        assertEquals(ClassName.bestGuess("String"), nameField.type());

        var ageField = classSpec.fieldSpecs().get(1);
        assertEquals("age", ageField.name());
        assertEquals(ClassName.bestGuess("Integer"), ageField.type());
    }

    @Test
    void generate_classWithFieldRequired_setsRequiredMode() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        var required = schema.putArray("required");
        required.add("name");
        var properties = schema.putObject("properties");
        properties.putObject("name").put("type", "string");

        var task = GenerationTask.builder()
                .className("RequiredDto")
                .classPath("RequiredDto")
                .schema(schema)
                .build();

        when(typeResolver.resolveType(any(JsonNode.class), eq("name"), eq("RequiredDto.name"), eq("RequiredDtoName")))
                .thenReturn(new TypeResolution(ClassName.bestGuess("String"), List.of()));

        // When
        var result = specGenerator.generate(task);

        // Then
        var classSpec = result.getTypeSpecs().get(result.getTypeSpecs().size() - 1);
        var nameField = classSpec.fieldSpecs().get(0);
        assertTrue(nameField.annotations().stream()
                .anyMatch(ann -> ann.toString().contains("REQUIRED")));
    }

    @Test
    void generate_classWithFieldNotRequired_setsNotRequiredMode() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        schema.putArray("required"); // empty required array
        var properties = schema.putObject("properties");
        properties.putObject("name").put("type", "string");

        var task = GenerationTask.builder()
                .className("OptionalDto")
                .classPath("OptionalDto")
                .schema(schema)
                .build();

        when(typeResolver.resolveType(any(JsonNode.class), eq("name"), eq("OptionalDto.name"), eq("OptionalDtoName")))
                .thenReturn(new TypeResolution(ClassName.bestGuess("String"), List.of()));

        // When
        var result = specGenerator.generate(task);

        // Then
        var classSpec = result.getTypeSpecs().get(result.getTypeSpecs().size() - 1);
        var nameField = classSpec.fieldSpecs().get(0);
        assertTrue(nameField.annotations().stream()
                .anyMatch(ann -> ann.toString().contains("NOT_REQUIRED")));
    }

    @Test
    void generate_classWithFieldDeprecated_addsDeprecatedOnField() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        var properties = schema.putObject("properties");
        properties.putObject("oldField")
                .put("type", "string")
                .put("deprecated", true);

        var task = GenerationTask.builder()
                .className("DtoWithDeprecatedField")
                .classPath("DtoWithDeprecatedField")
                .schema(schema)
                .build();

        when(typeResolver.resolveType(any(JsonNode.class), eq("oldField"), eq("DtoWithDeprecatedField.oldField"), eq("DtoWithDeprecatedFieldOldField")))
                .thenReturn(new TypeResolution(ClassName.bestGuess("String"), List.of()));

        // When
        var result = specGenerator.generate(task);

        // Then
        var classSpec = result.getTypeSpecs().get(result.getTypeSpecs().size() - 1);
        var oldField = classSpec.fieldSpecs().get(0);
        assertTrue(oldField.annotations().stream()
                .anyMatch(ann -> ann.toString().contains("Deprecated")));
    }

    @Test
    void generate_classWithFieldDescriptionAndExample_addsSchemaAnnotation() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        var properties = schema.putObject("properties");
        properties.putObject("username")
                .put("type", "string")
                .put("description", "User login")
                .put("example", "john_doe");

        var task = GenerationTask.builder()
                .className("UserDto")
                .classPath("UserDto")
                .schema(schema)
                .build();

        when(typeResolver.resolveType(any(JsonNode.class), eq("username"), eq("UserDto.username"), eq("UserDtoUsername")))
                .thenReturn(new TypeResolution(ClassName.bestGuess("String"), List.of()));

        // When
        var result = specGenerator.generate(task);

        // Then
        var classSpec = result.getTypeSpecs().get(result.getTypeSpecs().size() - 1);
        var usernameField = classSpec.fieldSpecs().get(0);

        var schemaAnnotationStr = usernameField.annotations().stream()
                .filter(ann -> ann.toString().contains("io.swagger.v3.oas.annotations.media.Schema"))
                .findFirst()
                .map(Object::toString)
                .orElse("");

        assertTrue(schemaAnnotationStr.contains("description"));
        assertTrue(schemaAnnotationStr.contains("User login"));
        assertTrue(schemaAnnotationStr.contains("example"));
        assertTrue(schemaAnnotationStr.contains("john_doe"));
    }

    @Test
    void generate_classFieldNameWithUnderscore_convertsToCamelCase() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        var properties = schema.putObject("properties");
        properties.putObject("first_name").put("type", "string");

        var task = GenerationTask.builder()
                .className("UnderscoreDto")
                .classPath("UnderscoreDto")
                .schema(schema)
                .build();

        when(typeResolver.resolveType(any(JsonNode.class), eq("first_name"), eq("UnderscoreDto.first_name"), eq("UnderscoreDtoFirst_name")))
                .thenReturn(new TypeResolution(ClassName.bestGuess("String"), List.of()));

        // When
        var result = specGenerator.generate(task);

        // Then
        var classSpec = result.getTypeSpecs().get(result.getTypeSpecs().size() - 1);
        var field = classSpec.fieldSpecs().get(0);
        assertEquals("firstName", field.name());
    }

    // ──────────────────────────────────────────────
    //  Class generation — support SchemaClassGenerator
    // ──────────────────────────────────────────────

    @Test
    void generate_classWithSchemaClassGenerator_usesGenerator() {
        // Given
        var schema = objectMapper.createObjectNode()
                .put("type", "object");

        var mockGenerator = mock(SchemaClassGenerator.class);
        when(mockGenerator.getAnnotationSpec())
                .thenReturn(AnnotationSpec.builder(ClassName.get("com.fasterxml.jackson.databind.annotation", "JsonDeserialize"))
                        .addMember("using", "$T.class", ClassName.bestGuess("CustomDeserializer"))
                        .build());

        var generatedTypeSpec = TypeSpec.classBuilder("CustomDeserializer")
                .addModifiers(Modifier.PUBLIC)
                .build();
        when(mockGenerator.generate(BASE_PACKAGE, "SchemaClassDto"))
                .thenReturn(generatedTypeSpec);

        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of(mockGenerator));

        var task = GenerationTask.builder()
                .className("SchemaClassDto")
                .classPath("SchemaClassDto")
                .schema(schema)
                .build();

        // When
        var result = specGenerator.generate(task);

        // Then
        var typeSpecs = result.getTypeSpecs();
        // Should contain generated class from SchemaClassGenerator + the main DTO class
        assertEquals(2, typeSpecs.size());
        assertEquals("CustomDeserializer", typeSpecs.get(0).name());
        assertEquals("SchemaClassDto", typeSpecs.get(1).name());

        verify(mockGenerator).generate(BASE_PACKAGE, "SchemaClassDto");
    }

    @Test
    void generate_classWithTypeClassGeneratorOnField_addsAnnotationAndType() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        var properties = schema.putObject("properties");
        properties.putObject("dateField").put("type", "string").put("format", "date");

        var task = GenerationTask.builder()
                .className("DtoWithDateField")
                .classPath("DtoWithDateField")
                .schema(schema)
                .build();

        var localDateType = ClassName.get("java.time", "LocalDate");
        when(typeResolver.resolveType(any(JsonNode.class), eq("dateField"), eq("DtoWithDateField.dateField"), eq("DtoWithDateFieldDateField")))
                .thenReturn(new TypeResolution(localDateType, List.of()));

        var mockTypeGenerator = mock(TypeClassGenerator.class);
        when(mockTypeGenerator.getAnnotationSpec())
                .thenReturn(AnnotationSpec.builder(ClassName.get("com.fasterxml.jackson.databind.annotation", "JsonDeserialize"))
                        .addMember("using", "$T.class", ClassName.bestGuess("MultiFormatLocalDateDeserializer"))
                        .build());

        var generatedTypeSpec = TypeSpec.classBuilder("MultiFormatLocalDateDeserializer")
                .addModifiers(Modifier.PUBLIC)
                .build();
        when(mockTypeGenerator.generate()).thenReturn(generatedTypeSpec);

        when(supportRegistry.findForType(localDateType)).thenReturn(List.of(mockTypeGenerator));

        // When
        var result = specGenerator.generate(task);

        // Then
        var typeSpecs = result.getTypeSpecs();
        // Should contain generated TypeClass + main class
        assertEquals(2, typeSpecs.size());
        assertEquals("MultiFormatLocalDateDeserializer", typeSpecs.get(0).name());
        assertEquals("DtoWithDateField", typeSpecs.get(1).name());

        // check field annotation
        var dateField = typeSpecs.get(1).fieldSpecs().get(0);
        assertTrue(dateField.annotations().stream()
                .anyMatch(ann -> ann.toString().contains("MultiFormatLocalDateDeserializer")));

        verify(mockTypeGenerator).generate();
    }

    @Test
    void generate_classWithRefField_includesNestedTask() {
        // Given
        when(supportRegistry.findForSchema(any(JsonNode.class))).thenReturn(List.of());
        var schema = objectMapper.createObjectNode()
                .put("type", "object");
        var properties = schema.putObject("properties");
        properties.putObject("address")
                .put("$ref", "#/components/schemas/AddressDto");

        var task = GenerationTask.builder()
                .className("DtoWithRef")
                .classPath("DtoWithRef")
                .schema(schema)
                .build();

        var refSchema = objectMapper.createObjectNode()
                .put("type", "object")
                .put("description", "address ref");

        var nestedTask = GenerationTask.builder()
                .className("AddressDto")
                .classPath("DtoWithRef.address")
                .schema(refSchema)
                .build();
        when(typeResolver.resolveType(any(JsonNode.class), eq("address"), eq("DtoWithRef.address"), eq("DtoWithRefAddress")))
                .thenReturn(new TypeResolution(ClassName.get("com.example", "AddressDto"), List.of(nestedTask)));

        // When
        var result = specGenerator.generate(task);

        // Then
        assertEquals(1, result.getTasks().size());
        var returnedTask = result.getTasks().get(0);
        assertEquals("AddressDto", returnedTask.getClassName());
        assertEquals("DtoWithRef.address", returnedTask.getClassPath());
        assertNotNull(returnedTask.getSchema());
    }

    private boolean hasAnnotation(TypeSpec typeSpec, String packageName, String simpleName) {
        var target = ClassName.get(packageName, simpleName);
        return typeSpec.annotations().stream()
                .anyMatch(ann -> ann.toString().contains(target.toString()));
    }

    private boolean hasAnnotationBestGuess(TypeSpec typeSpec, String canonicalName) {
        var target = ClassName.bestGuess(canonicalName);
        return typeSpec.annotations().stream()
                .anyMatch(ann -> ann.toString().contains(target.toString()));
    }
}