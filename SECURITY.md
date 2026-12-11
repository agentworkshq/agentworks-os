# Security policy

## Reporting a vulnerability

Please do not open a public issue for a security problem. Report it privately with GitHub's private vulnerability reporting: open the **Security** tab of this repository and choose **Report a vulnerability**.

Include what you found, the steps to reproduce it, the version you tested and, if you can, the impact you expect. We will confirm that we received the report, look into it, and keep you informed until it is fixed. Please give us reasonable time to release a fix before you publish details.

## Supported versions

| Version | Supported |
| --- | --- |
| 0.3.x | Yes |
| 0.2.x | No |
| 0.1.x | No |

Fixes land in the latest release only.

## Known limitations

These are known and are not vulnerabilities to report on their own. Plan your deployment with them in mind.

- **Email addresses are not verified at signup.** Anyone can sign up with an address they do not own while signup is open. Set `SIGNUP_ENABLED=false` to close it.
- **Rate limits are kept in memory and count per instance.** This includes the AI limits and the daily AI counter of each organization. They are reset when the API restarts and are not shared between instances.
- **AI features send text to a third party.** When AI is turned on, the text of an item a user explicitly asks the AI to work on leaves your server and goes to Groq, under Groq's terms. Members are replaced by neutral labels, but names, email addresses or other personal data that users typed into titles, descriptions, comments or the focus field are sent as written. The provider address must use `https`. Leave `GROQ_API_KEY` empty to keep everything on your server.
- **AI answers can be wrong or steered.** Text in a task or goal can try to change what the AI writes (prompt injection). The app only shows the answer; nothing is saved until a person presses a button.
- **Goal health and dashboard goal counts are capped.** They are computed in memory for at most 500 goals per product (health filter) and 1000 active goals per organization (dashboard); the API reports when a cap cut the result.
- **Login limits are per email address.** An attacker can use up someone's login attempts for one window, which blocks that person's logins until the window ends.
- **Logs and the database must be kept private.** Application logs and the PostgreSQL database contain personal data. Restrict access to them, and to the backups of them.
- **Forwarded headers are trusted only from private-network proxies.** With `TRUST_PROXY_HEADERS=true` the API reads the client address, scheme and host from `X-Forwarded-*` headers, and only when the request comes from a proxy on a local or private network address. Do not expose the API directly to untrusted networks while it is enabled.
- **Invite and password reset tokens appear in URLs.** The links in emails carry a token in the query string. Configure your reverse proxy not to record query strings in its access logs.

## Deployment advice

- Use a strong `DB_PASSWORD`. The API refuses the placeholder `agentworks` in production.
- Serve the app over HTTPS and set `APP_BASE_URL` to the `https` address, so the cookies are marked Secure.
- Keep `API_DOCS_ENABLED=false` in production.
- Keep your `.env` file out of version control and readable only by the account that runs the stack.
