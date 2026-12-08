# java-dto-generator

Generates Java DTO classes from [OpenAPI](https://spec.openapis.org/oas/latest.html) /
[AsyncAPI](https://www.asyncapi.com/) component schemas: data classes with Lombok,
Swagger annotations and custom Jackson serializers/deserializers for dates and localized strings.

## Modules

| Artifact | Description |
|---|---|
| `io.github.goldgshok:dto-generator-core` | Core library: schema loading, type resolution, Java source generation |
| `io.github.goldgshok:generator-plugin` | Maven plugin that runs generation as part of the build |

## Requirements

- Java 25+
- Maven 3.9.15+

## Usage

Add the plugin to your `pom.xml`:

```xml
<plugin>
    <groupId>io.github.goldgshok</groupId>
    <artifactId>generator-plugin</artifactId>
    <version>1.0.0</version>
    <configuration>
        <configFile>${project.basedir}/dto-generator.yaml</configFile>
    </configuration>
    <executions>
        <execution>
            <goals>
                <goal>generate-dto</goal>
            </goals>
        </execution>
    </executions>
</plugin>
```

Create `dto-generator.yaml` next to your `pom.xml`:

```yaml
dto-generator:
  output-dir: target/generated-sources
  targets:
    - url: https://example.com/asyncapi.json
      output-package: com.example.api.dto
      base-interface: com.example.api.dto.BaseDto   # optional
      type-overrides:                               # optional
        updateDate: java.time.LocalDateTime
      component-schemas:
        - com.example.api.dto.CarDto
```

Run:

```bash
mvn generate-sources
```

Generated `.java` files are written to `output-dir` (add it as a generated source root of your project).

## Configuration reference

| Key | Required | Description |
|---|---|---|
| `output-dir` | yes | Directory where generated `.java` files are written |
| `targets[].url` | yes | URL of the OpenAPI/AsyncAPI JSON document |
| `targets[].output-package` | yes | Java package of the generated classes |
| `targets[].base-interface` | no | Common interface implemented by all generated DTOs |
| `targets[].type-overrides` | no | Map of field name to fully-qualified Java type |
| `targets[].component-schemas` | yes | Names of `components/schemas` entries to generate |

## Schema extension: `x-java-type`

When the default `type`/`format` based mapping is not what you want, you can pin the exact Java type
right in the schema instead of listing every ambiguous field in `type-overrides`:

```json
"updateDate" : {
  "type" : "string",
  "format" : "date-time",
  "x-java-type" : "java.time.LocalDateTime"
},
"serviceTypesId" : {
  "type" : "array",
  "items" : { 
    "type" : "integer",
    "x-java-type" : "java.lang.Integer"
  },
  "x-java-type" : "java.util.List<java.lang.Integer>"
},
"sellers" : {
  "type" : "array",
  "items" : { 
    "$ref" : "#/components/schemas/com.example.garage.dto.SellerDto"
  },
  "x-java-type" : "java.util.List<com.example.garage.dto.SellerDto>"
}
```

Rules:

- `type-overrides` from the configuration wins over `x-java-type`, which in turn wins over the
  default `type`/`format` resolution;
- the extension only refines fields whose structure the schema leaves unspecified: for fields
  with `$ref`, `enum`, array `items` or object `properties`/`additionalProperties` (a schema)
  the schema structure wins, so `sellers` above becomes `List<SellerDto>` referencing the class
  generated into `output-package` rather than the source-service class named in the extension;
- can be placed on any property, as well as on array `items` (element type) and
  `additionalProperties` (map value type);
- supports primitives, simple and fully-qualified class names, nested classes and parameterized
  types (`java.util.List<java.lang.Integer>`, `java.util.Map<java.lang.String, java.util.List<java.lang.Integer>>`);
- a primitive is only valid as the field type itself — `java.util.List<int>` is not valid Java;
- an invalid value fails the build with `Invalid java type '<value>' for field '<field>'`.

## What is generated

- one data class per schema with Lombok `@Data`, `@Builder`, `@NoArgsConstructor`,
  `@AllArgsConstructor` and Swagger `@Schema` annotations;
- `enum` schemas become Java enums;
- nested object properties become nested DTO classes (resolved via `$ref`);
- `string` + `format: date` becomes `LocalDate` with a generated `MultiFormatLocalDateDeserializer`;
- `type-overrides` allows overriding the Java type of any field (e.g. `java.time.LocalDateTime`);
- the `x-java-type` schema extension pins the Java type directly in the schema (see the section above);
- localized string objects get generated `LocalizedStringSerializer` / `LocalizedStringDeserializer`.

Generated code relies on `lombok`, `io.swagger.core.v3:swagger-annotations` and Jackson
being available in the consuming project.

## Building from source

```bash
./mvnw clean verify
```

## Release process

Releases are automated with [git-cliff](https://git-cliff.org/) and
[Conventional Commits](https://www.conventionalcommits.org/):

- `feat:` triggers a **minor** version bump, `fix:` a **patch** bump, and a breaking change
  (`feat!`/`fix!` or a `BREAKING CHANGE:` footer) a **major** bump;
- any other included commit (`docs:`, `refactor:`, `perf:`) produces a **patch** release;
  `chore:`, `style:` and `test:` commits are skipped and never trigger a release;
- when such commits land on `main`, the `release` workflow verifies the build, computes the next
  version, updates it in every `pom.xml`, prepends the entry to `CHANGELOG.md` and opens a
  **release pull request**;
- merging that pull request (it goes through the usual branch-protection reviews) makes the
  workflow tag the release commit, publish the GitHub Release and deploy the artifacts to
  Maven Central.

## License

[Apache License 2.0](LICENSE)
