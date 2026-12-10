# Contributing to AgentWorks OS

Thank you for helping. Please read this page before you open a pull request. By taking part you agree to follow the [Code of Conduct](CODE_OF_CONDUCT.md). Report security problems privately, as described in [SECURITY.md](SECURITY.md), not in an issue.

For bigger changes, open an issue first so we can agree on the approach before you spend time on it. Keep each pull request to one change.

## Set up

Follow "Run locally for development" in the [README](README.md): Java 21, Maven, Node.js 24 and Docker.

## Project layout

The API is a modular monolith with the packages `shared`, `core`, `projects` and `ai` under `dev.agentworkshq.os`. A module never uses another module's entities or repositories. It uses only that module's public service interfaces and Spring events. For example, task code in `projects` gets the names of assignees and comment authors by calling the core module's `MemberDirectory`. It does not read the core tables or use their entities. If the interface lacks a method you need, add it to the core module's public interface. The web app mirrors this with one folder per module under `apps/web/src/modules`.

## Backend conventions

- **Response envelope.** Every endpoint returns `ResponseEntity<ApiResponse<T>>` with the HTTP status that fits: 201 for a created resource, 200 for the rest of the successes, and so on. The success message is short and says something.
- **Errors go through the error catalog.** Code never builds an error response by hand. It throws a subclass of `BaseException` with a constant from `ErrorMessages`, and `ControllerExceptionHandler` is the only place that turns exceptions into responses. A new kind of error gets a new constant with the right HTTP status. The catch-all handler returns a generic message, never the text of the exception.
- **DTOs only.** Controllers accept and return DTO records. They never expose entities. Controllers hold no business logic; services do.
- **Entities and soft delete.** Every entity extends `BaseEntity` and carries `@SQLRestriction("IS_DELETED = false")`. Rows are marked as deleted, not removed. Entities never set their own `id`, `createdOn` or `updatedOn`. A bulk `UPDATE` sets `UPDATED_ON` itself. Schema changes are Flyway migrations; never edit a migration that was released.
- **Pagination.** List endpoints are paginated and return `PageMetadata` with the standard field names.
- **JSON and time.** JSON properties are camelCase. Timestamps are ISO-8601 `Instant` values in UTC.
- **Logging.** Client errors (4xx) are logged at `warn`, server errors (5xx) at `error` with the stack trace. Passwords, tokens, email addresses and other personal data never appear in logs or in activity log entries.
- **Configuration.** Everything comes from environment variables. Nothing is hard-coded and no secret is committed. A new variable goes into `application.yml`, `.env.example` and the table in the README.
- **API documentation.** New endpoints document their responses in OpenAPI.

## Frontend conventions

- **Module folders.** Code of a module lives in `apps/web/src/modules/<module>`: pages, components, API calls, queries and routes. Pages are loaded lazily through the module's routes.
- **Shared components.** Components used by more than one module live in `apps/web/src/components`, and shadcn/ui primitives in `apps/web/src/components/ui`. Look there before you write a new one.
- **Theme tokens only.** Colors, spacing, radii and type come from the theme tokens in `apps/web/src/index.css`. Do not write raw color values or one-off sizes in components.
- **No remote resources at runtime.** The app must not load fonts, scripts, styles, images or data from other sites. Fonts and icons are bundled with the app.
- **Server state.** Data from the API is read and changed with TanStack Query. The API enforces permissions; the web app only decides what to show.

## Run the tests

```sh
mvn -f apps/api verify          # unit and integration tests; needs Docker running
npm --prefix apps/web ci
npm --prefix apps/web run lint
npm --prefix apps/web run build
```

The integration tests start PostgreSQL in a container, so Docker must be running. New behavior comes with tests, including the failure cases. The web app has no automated tests yet; check your change in the browser as well.

## Commit messages

Use [Conventional Commits](https://www.conventionalcommits.org/): `type(scope): short summary` in the imperative, for example:

```
feat(core): add password reset
fix(web): show an error when the member list fails to load
docs: describe the reverse proxy settings
```

Common types are `feat`, `fix`, `docs`, `refactor`, `test`, `build`, `ci` and `chore`. Common scopes are `api`, `web`, `core` and `projects`. Explain the reason for the change in the body when it is not obvious.

## Pull request checklist

- [ ] The change is focused and explained in the description.
- [ ] `mvn -f apps/api verify` passes.
- [ ] `npm --prefix apps/web run lint` and `npm --prefix apps/web run build` pass.
- [ ] Endpoints return `ResponseEntity<ApiResponse<T>>`, errors use the error catalog, and controllers return DTOs.
- [ ] New entities extend `BaseEntity`; schema changes are new Flyway migrations.
- [ ] New lists are paginated.
- [ ] Nothing sensitive is logged or written to the activity log.
- [ ] New settings are documented in `.env.example` and the README.
- [ ] The web changes use theme tokens and shared components, and load nothing from other sites.
- [ ] Tests cover the new behavior and its failure cases.
- [ ] Documentation is updated where it changed.
