# AgentWorks OS

AgentWorks OS is an open-source, self-hosted suite of business tools for founders and small startups. It is a modular monolith: a Spring Boot API with a PostgreSQL database, and a React web app. You run it on your own server and keep your data there.

The first module is Projects: products, teams and tasks. It sits on the core features every module shares: accounts, organizations, members and roles.

By AgentWorks HQ (https://agentworkshq.dev). Licensed under Apache-2.0.

## Features

- **Organizations.** Signing up creates an organization and makes the new account its administrator. A person belongs to one organization at a time.
- **Signup switch.** `SIGNUP_ENABLED=false` closes public signup. People who have an invite can still create their account.
- **Products.** Administrators create, edit and delete products.
- **Teams.** Each product has teams with a description, an optional lead and a list of members. Administrators manage every team; a team lead manages the members of the team they lead.
- **Invites.** Administrators invite people by email with a role. Invites can be sent again or revoked, and expire after `INVITE_EXPIRY_DAYS`.
- **Members and roles.** The roles are administrator, lead and member. Administrators change roles and can deactivate, reactivate or remove members. The owner of an organization and the last administrator cannot be demoted or removed.
- **Tasks.** Every product has tasks with a title, description, status (to do, in progress, in review, done), priority, assignee, team, due date and reporter. Administrators and leads manage all tasks. A member can create tasks and can edit or move only the tasks assigned to them or reported by them; a member can assign a task only to themselves.
- **Board.** Each product has a board with one column per status. Drag a task between columns or inside a column; the order is saved. The board shows the first 500 tasks of a product and says so when there are more.
- **List and filters.** The list view of a product pages through its tasks and filters them by search text, status, priority, assignee, team and overdue. It sorts by created date, due date or priority. The filters, the sorting and the page are kept in the address.
- **My tasks.** A page with the tasks assigned to you across all products, filtered by search text, status, priority and overdue.
- **Comments.** Anyone in the organization can comment on a task. Authors edit their own comments; authors and administrators delete them.
- **Dashboard.** Shows the number of products, teams, active members and pending invites, and the number of open tasks, overdue tasks and your own open tasks.
- **Activity log.** Records sign-ins, invites, role changes, membership changes and changes to products, teams, tasks and comments. It never stores the text of a comment. Only administrators can read it.
- **Password reset.** A reset link is sent by email; it works once and expires after `PASSWORD_RESET_EXPIRY_MINUTES`.
- **Rate limits** on signup, login, invites and password reset, configurable per variable.

## Quick start

You need Docker with Docker Compose.

1. Clone the repository and change into its folder:

   ```sh
   git clone https://github.com/agentworkshq/agentworks-os.git
   cd agentworks-os
   ```

2. Copy the example settings:

   ```sh
   cp .env.example .env
   ```

3. Open `.env` and set `DB_PASSWORD` to a strong value. The API refuses the placeholder `agentworks`, and it refuses `DB_PASSWORD` left out.
4. Build and start everything:

   ```sh
   docker compose up --build
   ```

5. Open http://localhost:3000 and choose "Create a workspace" to create the first account. It becomes the administrator of a new organization.

Mail sent by the application (invites, password reset) is caught by Mailpit and can be read at http://localhost:8025. To send real mail, set the `SMTP_*` and `MAIL_FROM` variables.

The first start can take a few minutes: the images are built and the API runs its database migrations. The web app starts once the API reports healthy, so wait for `docker compose ps` to show every service as healthy.

Only the web port (3000) and the Mailpit UI (8025) are published, on the loopback interface. PostgreSQL and the API are reachable only inside the Docker network. The database is kept in the named volume `postgres-data`.

The stack runs the API with the production profile. The API refuses to start when `DB_URL`, `DB_USER`, `DB_PASSWORD` or `APP_BASE_URL` is missing, or when the password is the placeholder. Compose supplies `DB_URL` and the other values it needs itself.

## Run locally for development

### Prerequisites

- Java 21 and Maven
- Node.js 24
- Docker with Docker Compose

### 1. Start PostgreSQL and Mailpit

```sh
docker compose -f docker-compose.dev.yml up -d
```

This starts only PostgreSQL and Mailpit, published on the loopback interface (ports 5432, 1025 and 8025). Mail sent by the API appears in Mailpit at http://localhost:8025.

### 2. Start the API

```sh
mvn -f apps/api spring-boot:run
```

A `.env` file in the repository root is picked up automatically; see [Configuration](#configuration). Without one, the local defaults apply.

The API listens on http://localhost:8080. Check it at http://localhost:8080/api/actuator/health. With the default `API_DOCS_ENABLED=true`, the Swagger UI is at http://localhost:8080/api/swagger-ui.html.

### 3. Start the web app

In a second terminal:

```sh
cd apps/web
npm install
npm run dev
```

Open http://localhost:5173. The home page shows the API status. Requests to `/api` are forwarded to the API.

### Demo data

To try the app with sample data, run the API locally with the `demo` profile and a password for the demo users (8 to 72 characters):

```sh
SPRING_PROFILES_ACTIVE=demo DEMO_PASSWORD='choose-a-password' mvn -f apps/api spring-boot:run
```

In PowerShell, set the variables first: `$env:SPRING_PROFILES_ACTIVE='demo'; $env:DEMO_PASSWORD='choose-a-password'; mvn -f apps/api spring-boot:run`.

On start it creates the organization "Demo Organization" with four members (one administrator, one lead and two members, all with the password you set), one product named "Demo Product", two teams (Platform and Design), 14 tasks in different statuses and two goals, one on track and one at risk, with about half of the tasks linked to them. It creates no comments, invites or activity entries. When the demo organization exists already, nothing is created again, except that each of its products that has no goals yet gets the two goals, once: with the demo tasks if the product has no tasks, otherwise by linking every second existing task to them. Log in as `admin@demo.example` with the password you set. The other users are `dana@demo.example`, `sam@demo.example` and `riley@demo.example`.

The demo profile cannot be used in production: the full stack (`docker compose up --build`) always runs the production profile, and the API refuses to start when both profiles are active.

## Configuration

Everything is configured with environment variables. [.env.example](.env.example) lists them in groups with a comment for each. To use it, create a `.env` file in the repository root:

```sh
cp .env.example .env
```

Docker Compose reads the file, and so does the API when it is started from `apps/api`, as in the commands above. Environment variables set in the shell take precedence over the file. Write plain `KEY=value` lines, without quotes or `export`.

`.env.example` is written for the full stack. When you run the API outside Docker, set `SMTP_HOST=localhost`, `APP_BASE_URL=http://localhost:5173` and, if you want the Swagger UI, `API_DOCS_ENABLED=true`.

Defaults in the table are those of the API when the variable is not set. Where Docker Compose uses a different value, it is noted.

| Variable | Default | What it does |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | none (Compose: `prod`) | Active profile. `prod` checks the required settings at startup; `demo` seeds sample data and is refused together with `prod`. |
| `DB_URL` | `jdbc:postgresql://localhost:5432/agentworks` | JDBC URL of PostgreSQL. Compose sets it to the `postgres` service. Required with `prod`. |
| `DB_USER` | `agentworks` | Database user, for the API and the PostgreSQL container. Required with `prod`. |
| `DB_PASSWORD` | `agentworks` (local development only) | Database password. Required with `prod`, where the placeholder `agentworks` is refused. |
| `DB_HOST_PORT` | `5432` | Host port of PostgreSQL in `docker-compose.dev.yml`. If you change it, change the port in `DB_URL` too. |
| `APP_BASE_URL` | `http://localhost:5173` (Compose: `http://localhost:3000`) | Public address of the web app. Used in links in emails and to decide whether cookies are Secure. Required with `prod`. |
| `WEB_HOST_PORT` | `3000` | Host port of the web app in Compose. |
| `MAILPIT_HOST_PORT` | `8025` | Host port of the Mailpit UI. |
| `SESSION_COOKIE_SECURE` | empty | `true` or `false` marks the session and CSRF cookies Secure or not. Empty means Secure when `APP_BASE_URL` starts with `https`. |
| `TRUST_PROXY_HEADERS` | `false` (Compose: `true` for the API) | Take the client address, scheme and host from `X-Forwarded-*` headers of a proxy on a private or local address. See [Behind a reverse proxy](#behind-a-reverse-proxy). |
| `API_DOCS_ENABLED` | `true` (Compose: `false`) | Serves the OpenAPI document and Swagger UI. |
| `SIGNUP_ENABLED` | `true` | `false` closes public signup; invited people can still create their account. |
| `INVITE_EXPIRY_DAYS` | `7` | Days an invite link works. |
| `PASSWORD_RESET_EXPIRY_MINUTES` | `60` | Minutes a password reset link works. |
| `SMTP_HOST` | `localhost` (Compose: `mailpit`) | SMTP server host. |
| `SMTP_PORT` | `1025` | SMTP server port. |
| `SMTP_USER` | empty | SMTP user name; empty for Mailpit. |
| `SMTP_PASS` | empty | SMTP password; empty for Mailpit. |
| `MAIL_FROM` | `no-reply@localhost` | Sender address of outgoing mail. |
| `RATE_LIMIT_WINDOW` | `1m` | Length of the standard rate limit window, for example `30s`, `1m` or `1h`. |
| `RATE_LIMIT_INVITE_CREATE` | `20` | Invites one administrator may create per window. |
| `RATE_LIMIT_INVITE_ACCEPT` | `10` | Attempts to accept an invite per client address and window. |
| `RATE_LIMIT_INVITE_RESEND` | `20` | Invites one administrator may send again per window. One invite is also sent again at most once a minute. |
| `RATE_LIMIT_LOGIN` | `10` | Login attempts per client address, and per email address, per window. |
| `RATE_LIMIT_SIGNUP` | `5` | Signup attempts per client address within the signup window. |
| `RATE_LIMIT_SIGNUP_WINDOW` | `1h` | Length of the signup window. |
| `RATE_LIMIT_FORGOT_PASSWORD` | `5` | Reset link requests per client address, and per email address, within the forgot-password window. |
| `RATE_LIMIT_FORGOT_PASSWORD_WINDOW` | `1h` | Length of the forgot-password window. |
| `RATE_LIMIT_RESET_PASSWORD` | `10` | Attempts to set a new password per client address and window. |
| `RATE_LIMIT_AI` | `10` | AI calls per user and window, across all AI features. |
| `DEMO_PASSWORD` | empty | Password of the demo users. Required with the `demo` profile. |
| `GROQ_API_KEY` | empty | Groq API key. AI is on only when this and `GROQ_MODEL` are set. See [AI features](#ai-features-optional). |
| `GROQ_MODEL` | empty | Name of the Groq model to use. There is no default. |
| `GROQ_BASE_URL` | `https://api.groq.com/openai/v1` | Base address of the OpenAI-compatible API. Must use `https` and have a host and no user name or password, or the API does not start. Only its scheme and host are logged. |
| `AI_ALLOW_INSECURE_PROVIDER_URL` | `false` | Allows a plain `http` address in `GROQ_BASE_URL`, for a local fake server only. The API refuses to start with it in production. |
| `AI_TIMEOUT_SECONDS` | `30` | Seconds to wait for the provider's answer. Connecting is cut off after 5 seconds. |
| `AI_MAX_INPUT_CHARS` | `8000` | Most characters of the user's text sent in one call. |
| `AI_MAX_OUTPUT_TOKENS` | `800` | Most tokens the provider may write in one answer. |
| `AI_DAILY_LIMIT_PER_ORG` | `200` | AI calls one organization may make per UTC day. |

## AI features (optional)

AI features are optional and off by default. The app works the same without them.

**Turn them on.** Create an API key in the [Groq console](https://console.groq.com), then set `GROQ_API_KEY` and `GROQ_MODEL` in your `.env`. The model is your choice: use any chat model your Groq account offers. AI is on only when both are set. Administrators can check the setup with the ping call (`POST /api/ai/ping`), and everybody can see whether AI is on with `GET /api/ai/status` (only administrators see the model name).

**What leaves your server.** Only the text of the item a user explicitly asks the AI to work on. It is sent to Groq and handled under Groq's terms. Nothing is sent in the background. Prompts, answers and the key are never written to the logs; the audit trail records only that an AI feature was used and its name. The provider address (`GROQ_BASE_URL`) must use `https`; the API does not start with a plain `http` address, one without a host, or one that contains a user name or password.

**What the features send.** Two features use AI today. Both only return suggestions: nothing is saved until a person presses a button to create or change something. People recorded in the app are replaced by neutral labels such as "Person A", and no ids, email addresses or user names of members are sent. Text that users typed is different: names, email addresses or other personal data inside titles, descriptions, comments or the focus field are sent as written, so avoid typing personal data that you do not want to share. Answers can be wrong, and text inside the item can try to steer the AI (prompt injection) and skew what it suggests; this is why the app never saves an answer by itself.

- *Task ideas for a goal* (administrators and leads, from a goal) sends the product name, the goal's title and description, the optional focus you type (up to 300 characters) and the titles of up to 30 tasks already on the goal (the newest ones). It sends no dates, status, owner or task descriptions. Suggestions that repeat an existing task are removed from the answer.
- *Task summary* (any member who can read the task) sends the task's title, description, status, priority and due date, and up to the latest 30 comments (each cut to 600 characters), with their authors replaced by labels. A task with no description and no comments is not sent.

Text longer than `AI_MAX_INPUT_CHARS` is cut, and the answer says so.

**Limits.** Each user may make `RATE_LIMIT_AI` calls per window, and each organization `AI_DAILY_LIMIT_PER_ORG` calls per UTC day. Text longer than `AI_MAX_INPUT_CHARS` is cut at a word, and the cut is reported to the feature. The daily counter of each organization and the per-user counters are kept in memory: they start again when the API restarts and are not shared between instances. A call that fails still counts. Calls are not retried automatically.

**Without a key.** AI endpoints answer "AI is not configured" and nothing else changes.

## Behind a reverse proxy

In the full stack, the web container (nginx) serves the app, forwards `/api` to the API and sets `Host`, `X-Forwarded-For` and `X-Forwarded-Proto`. It speaks plain HTTP. To serve the app over HTTPS, put a reverse proxy that terminates TLS in front of it and forward to the web port, for example `http://127.0.0.1:3000`; that port is published on the loopback interface only.

- **Public address.** Set `APP_BASE_URL` to the public address, for example `https://os.example.com`, before you start the stack. Links in emails use it.
- **Secure cookies.** When `APP_BASE_URL` starts with `https`, the session and CSRF cookies are marked Secure. `SESSION_COOKIE_SECURE=true` or `false` overrides this.
- **Forwarded headers.** `TRUST_PROXY_HEADERS` is `false` by default. Set it to `true` only when a trusted proxy sits in front of the API and sets `X-Forwarded-For`, `X-Forwarded-Proto` and `Host`; rate limits then count the real client address and the request scheme is correct. Keep it `false` otherwise, because anyone who can reach the API directly could fake these headers. Only proxies on a local or private network address are trusted. Compose sets it to `true` for the API only, because the nginx container is the only thing that can reach it.
- **Your proxy.** Have it send `X-Forwarded-For` and `X-Forwarded-Proto: https`, and keep the `Host` header. The nginx in the stack passes `X-Forwarded-Proto` on when it is `https`.
- **Access logs.** Invite and password reset links carry a token in the query string. Configure the proxy not to record query strings in its access logs.

## Project structure

```
apps/
  api/                    Spring Boot API (Java 21, Maven)
    src/main/java/dev/agentworkshq/os/
      shared/             response envelope, exceptions, base entity, paging, startup checks
      core/               accounts, organizations, members, invites, activity log, security
      projects/           products, teams, tasks and comments
      ai/                 reserved for the planned AI features (empty)
      demo/               sample data for the demo profile
    src/main/resources/
      db/migration/       Flyway migrations
    Dockerfile
  web/                    React web app (Vite, TypeScript, Tailwind, shadcn/ui, TanStack Query)
    src/
      components/         shared components and shadcn/ui primitives
      modules/core/       pages, API calls and routes of the core module
      modules/projects/   pages, API calls and routes of the Projects module
      lib/                helpers shared by all modules
    nginx.conf            web server settings of the container
    Dockerfile
docker-compose.yml        the full stack
docker-compose.dev.yml    PostgreSQL and Mailpit for local development
.env.example              every environment variable
```

A module uses another module only through its public service interfaces and Spring events, never through its entities or repositories. For example, the tasks of the Projects module show people's names through the core module's member directory, and never read its tables.

## Build and test

```sh
mvn -f apps/api verify          # needs Docker running for the integration tests
npm --prefix apps/web ci
npm --prefix apps/web run lint
npm --prefix apps/web run build
```

The API tests start PostgreSQL in a container. The web app has no automated tests yet; CI runs lint and the build. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Troubleshooting

**The API logs "password authentication failed" after I changed `DB_PASSWORD`.** The database user's password is only set when the data volume is first created, so changing `DB_PASSWORD` later does not change it in the database. Do one of the following:

- Set `DB_PASSWORD` back to the original value.
- Change the password inside the running database with `ALTER USER`.
- For a throwaway installation with no data worth keeping, remove the volume with `docker compose down -v` and start again. Note that `down -v` deletes all data.

## Roadmap

These are plans, not promises, and none of them is built yet.

- **Subtasks**, **labels**, **attachments** and **notifications** for tasks in the Projects module.
- **AI features** using Groq. The provider layer and its limits are in place; the features that use it are planned.
- **Sales** and **Tech** modules.

## Known limitations

- Email addresses are not verified at signup.
- The goal health filter and the dashboard goal counts are computed in memory, with caps: the filter looks at the first 500 goals of a product in the chosen order, and the dashboard counts at most 1000 active goals of the organization. When a cap cuts anything, the response metadata says so (`healthFilterTruncated`, `goalCountsTruncated`).
- Linking tasks to a goal from the goal page sends one request per task, up to 20 tasks at a time.
- The owner and assignee pickers show the first 100 members of the organization.
- AI suggestions and summaries can be wrong, and text in a task or goal can steer them (prompt injection). Nothing is saved until a person presses a button.
- All rate limits, including the AI limits and the daily AI counter of each organization, are kept in memory and count per instance. They are reset when the API restarts and are not shared between several instances.
- Login attempts are limited per email address as well as per client address, so someone can use up another person's attempts for one window.
- A person belongs to one organization at a time.
- Mail is sent while the request runs, and a failed email is not retried automatically. An invite can be sent again by an administrator.
- The web app has no automated tests yet.
- The full stack serves plain HTTP; HTTPS needs a reverse proxy in front.

More about security in [SECURITY.md](SECURITY.md).

## Contributing and conduct

Contributions are welcome; read [CONTRIBUTING.md](CONTRIBUTING.md) first. Everyone taking part is expected to follow the [Code of Conduct](CODE_OF_CONDUCT.md).

## License

AgentWorks OS is licensed under the Apache License 2.0. See [LICENSE](LICENSE).
