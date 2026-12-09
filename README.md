# AgentWorks OS

Open-source, self-hosted operating system for founders and small startups.
Modular monolith: React + Spring Boot. Module 1: Projects.

By AgentWorks HQ (https://agentworkshq.dev). Licensed under Apache-2.0.

## Run the full stack

`docker compose up --build` builds and starts PostgreSQL, Mailpit, the API and the web app. It runs the
API with the production profile, so a strong database password is required.

```sh
cp .env.example .env
# edit .env: set DB_PASSWORD to a strong value (the placeholder "agentworks" is refused)
docker compose up --build
```

Open http://localhost:3000. Mail sent by the API appears in Mailpit at http://localhost:8025. Only the web
port and the Mailpit UI are published, on the loopback interface; PostgreSQL and the API are reachable only
inside the Docker network.

The first start can take a few minutes: the images are built and the API runs its database migrations.
The web app starts once the API reports healthy, so wait for `docker compose ps` to show every service as
healthy.

The API refuses to start when `DB_URL`, `DB_USER`, `DB_PASSWORD` or `APP_BASE_URL` is missing, or when the
password is the placeholder. Compose supplies the other values itself.

## Run locally for development

### Prerequisites

- Java 21 and Maven
- Node.js 24
- Docker with Docker Compose

### 1. Start PostgreSQL and Mailpit

```sh
docker compose -f docker-compose.dev.yml up -d
```

This starts only PostgreSQL and Mailpit, published on the loopback interface (ports 5432, 1025 and 8025).
Mail sent by the API appears in Mailpit at http://localhost:8025.

### 2. Start the API

```sh
mvn -f apps/api spring-boot:run
```

A `.env` file in the repository root is picked up automatically; see [Configuration](#configuration).
Without one, the local defaults apply.

The API listens on http://localhost:8080. Check it at http://localhost:8080/api/actuator/health.

### 3. Start the web app

In a second terminal:

```sh
cd apps/web
npm install
npm run dev
```

Open http://localhost:5173. The home page shows the API status. Requests to `/api` are forwarded to the API.

### Demo data

To try the app with sample data, run the API locally with the `demo` profile and a password for the demo
users (8 to 72 characters):

```sh
SPRING_PROFILES_ACTIVE=demo DEMO_PASSWORD='choose-a-password' mvn -f apps/api spring-boot:run
```

On start it creates the organization "Demo Organization" with one admin, one product, two teams and three
more members; it does nothing if they exist already. Log in as `admin@demo.example` with the password you
set. The other users are `dana@demo.example`, `sam@demo.example` and `riley@demo.example`.

The demo profile cannot be used in production: the full stack (`docker compose up --build`) always runs
the production profile, and the API refuses to start when both profiles are active.

## Configuration

The defaults work for local development without any setup. [.env.example](.env.example) lists every variable.

`.env.example` is written for the full stack. When you run the API outside Docker, set `SMTP_HOST=localhost`, `APP_BASE_URL=http://localhost:5173` and `API_DOCS_ENABLED=true` if you want the local values.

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
