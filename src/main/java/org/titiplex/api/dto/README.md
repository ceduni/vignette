# `api/dto/` — request and response bodies

Java `record`s exchanged with the frontend. Entities are never returned directly.

- `*Request` / `*RequestBody`: JSON sent by the client.
- `*Response` / `*Dto` / `*RowDto`: JSON returned. Most have a static `from(entity)` factory.
- `ApiError`: body of every error response.

Give each record a class-level `@Schema(name = ..., description = ...)` (name without the `Dto` suffix) and describe each field with `@Schema` so it appears in Swagger. List the allowed values of string-typed enums in the description.
