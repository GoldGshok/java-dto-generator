## [1.0.1] - 2026-12-08

### Fixed

- Prefer schema structure over x-java-type and drop java.lang imports

## [1.0.0] - 2026-12-02

### Added

- Initial public release: core library that generates Java DTO classes from OpenAPI/AsyncAPI component schemas
- Maven plugin that runs the generation as part of the build
- `x-java-type` schema extension for pinning the exact Java type of a field directly in the schema

### Fixed

- Remove self-forking @Execute from generate-dto mojo
- Bump bundled Maven wrapper to 3.9.16 and align README requirement
- Force HTTP/1.1 schema client to prevent endless hang
- Resolve $ref before x-java-type in TypeResolver
