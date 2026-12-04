# Generator templates

`model.mustache` and `beanValidation.mustache` are modified copies of the `JavaSpring` templates from
[OpenAPI Generator](https://github.com/OpenAPITools/openapi-generator) 7.23.0
(`org.openapitools:openapi-generator:7.23.0`), licensed under the Apache License, Version 2.0
(https://www.apache.org/licenses/LICENSE-2.0).

Changes:

- `model.mustache`: adds a comment and the `com.fasterxml.jackson.annotation.JsonValue` import that the generator drops when normalizing enum-bearing `oneOf` models.
- `beanValidation.mustache`: adds `@NotNull` only for properties that are required, not read-only and not nullable.

`../private-result-generation-v1.json` lists the generator settings and the SHA-256 of both templates.
