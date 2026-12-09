## What and why

<!-- What does this change, and why? Link the issue if there is one. -->

## How it was tested

## Checklist

- [ ] The change is focused and explained above.
- [ ] `mvn -f apps/api verify` passes.
- [ ] `npm --prefix apps/web run lint` and `npm --prefix apps/web run build` pass.
- [ ] Endpoints return `ResponseEntity<ApiResponse<T>>`, errors use the error catalog, and controllers return DTOs.
- [ ] New entities extend `BaseEntity`; schema changes are new Flyway migrations.
- [ ] New lists are paginated.
- [ ] Nothing sensitive is logged or written to the activity log.
- [ ] New settings are documented in `.env.example` and the README.
- [ ] Web changes use theme tokens and shared components, and load nothing from other sites.
- [ ] Tests cover the new behavior and its failure cases.
- [ ] Documentation is updated where it changed.
