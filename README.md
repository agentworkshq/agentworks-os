# AgentWorks OS

Open-source, self-hosted operating system for founders and small startups.
Modular monolith: React + Spring Boot. Module 1: Projects.

By AgentWorks HQ (https://agentworkshq.dev). Licensed under Apache-2.0.

## Run locally

### Prerequisites

- Java 21 and Maven
- Node.js 24
- Docker with Docker Compose

### 1. Start PostgreSQL and Mailpit

```sh
docker compose up -d
```

Mail sent by the API appears in Mailpit at http://localhost:8025.

### 2. Start the API

```sh
mvn -f apps/api spring-boot:run
```

A `.env` file in the repository root is picked up automatically; see [Configuration](#configuration).

The API listens on http://localhost:8080. Check it at http://localhost:8080/api/actuator/health.

### 3. Start the web app

In a second terminal:

```sh
cd apps/web
npm install
npm run dev
```

Open http://localhost:5173. The home page shows the API status. Requests to `/api` are forwarded to the API.

## Configuration

The defaults work for local development without any setup. [.env.example](.env.example) lists every variable.

To override them, create a `.env` file in the repository root:

```sh
cp .env.example .env
```

Docker Compose reads it, and so does the API when it is started from `apps/api`, as the command above
does. Environment variables set in the shell take precedence over the file. Write plain `KEY=value`
lines, without quotes or `export`.

If port 5432 is already in use, set `DB_HOST_PORT` to a free port and use the same port in `DB_URL`.

Set `SIGNUP_ENABLED=false` to stop new signups. People who are invited can still create their account.

Password reset sends a link by mail, so it needs the SMTP settings and `APP_BASE_URL`. The link works once
and expires after `PASSWORD_RESET_EXPIRY_MINUTES` (default 60).

## Behind a reverse proxy

Set `APP_BASE_URL` to the public address. When it starts with `https`, the session and CSRF cookies are
marked Secure; `SESSION_COOKIE_SECURE=true` or `false` overrides this.

`TRUST_PROXY_HEADERS` is `false` by default. Set it to `true` only when a trusted proxy sits in front of
the API and sets `X-Forwarded-For`, `X-Forwarded-Proto` and `Host`; rate limits then count the real client
address and the request scheme is correct. Keep it `false` otherwise, because anyone who can reach the API
directly could fake these headers. Only proxies on a local or private network address are trusted.

Set `API_DOCS_ENABLED=false` to switch off the OpenAPI document and Swagger UI.

## Build and test

```sh
mvn -f apps/api verify   # needs Docker running for the integration tests
cd apps/web && npm install && npm run build
```
