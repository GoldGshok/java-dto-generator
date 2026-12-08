# AGENT Instructions

# Testing Guidelines
- Use JUnit 5 for assertions and Mockito for mocks.
- Name test methods following the pattern: `method_case_result`.
- Every test must strictly follow the Arrange-Act-Assert structure (using `// Given`, `// When`, `// Then` comments).
- Do not write tests for simple getters, setters, and DTOs.

# Coding Guidelines
- Use constructor injection instead of field `@Autowired`.
- Do not add comments that merely restate what the code does.
- Do not refactor or reformat unrelated files unless explicitly requested in the task.
- Use clear, readable names for methods, classes, and variables.