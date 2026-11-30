# Repository Guidelines

## Project Structure & Module Organization

This repository combines a Java API and a Vue admin frontend. `backend/src/main/java` contains Spring Boot code; database migrations belong in `backend/src/main/resources/db/migration` and follow Flyway names such as `V1__descripcion.sql`. Backend tests are under `backend/src/test/java`. The frontend is a pnpm workspace in `frontend/`: the active Ant Design app is `frontend/apps/web-antd`, shared packages are in `frontend/packages`, and tooling/configuration lives in `frontend/internal`. Project notes and deployment assets are in `docs/` and `infra/`.

## Build, Test, and Development Commands

Run frontend commands from `frontend/` after installing the required Node and pnpm versions (`frontend/package.json`):

- `pnpm install` installs workspace dependencies.
- `pnpm dev:antd` starts the web app in development mode.
- `pnpm build:antd` builds the Ant Design app.
- `pnpm test:unit` runs Vitest unit tests; `pnpm lint` and `pnpm check` run lint and repository checks.

Run backend commands from the repository root with `./backend/mvnw -f backend/pom.xml spring-boot:run` or `./backend/mvnw -f backend/pom.xml test`. Copy `.env.example` to `.env` and configure a local database before starting the API.

## Coding Style & Naming Conventions

Follow nearby code and the repository's configured formatters and linters; use `pnpm format` and `pnpm lint` for frontend changes. Keep Java packages under `res.restaurante.restaurante` and follow existing class naming. Use descriptive Spanish names where the surrounding domain code does. Name Flyway migrations with an increasing version and short snake case description, for example `V2__crear_producto.sql`.

## Testing Guidelines

Frontend unit tests use Vitest and are typically named `*.test.ts` or placed under `__tests__/`; run a focused test with `pnpm exec vitest run path/to/file.test.ts` from `frontend/`. Backend tests use the Maven test lifecycle and belong in `backend/src/test/java`, conventionally ending in `Test.java`. Add or update tests for behavior changes; no repository-wide coverage threshold is configured.

## Commit & Pull Request Guidelines

Use Conventional Commit prefixes reflected in the project history and frontend tooling: `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, or `chore:`. Keep the subject concise and specific. Pull requests should explain the user-visible change, link related work when available, list validation commands run, and include screenshots for UI changes. Call out database migration or configuration changes explicitly.

## Security & Configuration

Keep real `.env` files and credentials out of Git; update example templates when configuration changes. Use a unique `JWT_SECRET` of at least 32 bytes and never log passwords, tokens, secrets, or payment data. Schema changes must use Flyway migrations rather than relying on Hibernate to create tables.
