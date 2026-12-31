# DevAgent AI

An AI-powered software engineering agent designed to turn a GitHub Issue
labeled `ai-ready` into a proposed Java code change and a pull request
for human review.

## Current status — Phase 2: GitHub webhook

The Phase 1 Maven foundation and health endpoint remain available. Phase 2
receives authenticated GitHub issue-label events for one configured repository,
validates and filters them, and records accepted triggers in memory.
It does not call the GitHub REST API, generate code, enqueue durable jobs, or
create branches or pull requests yet. Claude and MCP integration remain planned.

## Technology stack

- Java 21
- Maven 3.9+
- Spring Boot 3.5.16
- JUnit 5 and Spring Boot Test

No new Maven dependencies were needed for Phase 2. HMAC uses the Java standard library; JSON parsing uses Jackson supplied by Spring Boot.

## Project structure

```text
devagent-ai/
├── pom.xml                 # Maven parent and module configuration
├── devagent-app/           # Runnable Spring Boot application
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/devagent/
│       │   │   ├── DevAgentApplication.java
│       │   │   ├── api/                  # HealthController, WebhookController
│       │   │   ├── config/               # WebhookSettings
│       │   │   ├── security/             # WebhookSignatureValidator
│       │   │   └── webhook/              # Service, outcome and registry
│       │   └── resources/application.properties
│       └── test/java/com/devagent/       # Unit and HTTP integration tests
├── devagent-mcp-server/    # POM-only placeholder until Phase 4
├── scripts/test-webhook.ps1 # Local signed-request demonstration
├── .java-version
├── .env.example
├── .gitignore
└── README.md
```

## Compile, build and run

From the project root, using Git Bash, PowerShell or another terminal:

```bash
java -version
mvn -version
mvn clean compile
mvn clean verify
java -jar devagent-app/target/devagent-app-0.2.0.jar --server.address=127.0.0.1
```

The executable JAR belongs to the application module. The parent and planned
MCP module have POM packaging. The command intentionally binds to loopback for
local testing and uses port 8081 to avoid conflict with DBSentinel.

Open http://localhost:8081/health or run in another Git Bash terminal:

```bash
curl -i http://localhost:8081/health
```

Expected HTTP 200 with body:

```json
{"status":"UP"}
```

The endpoint reports process responsiveness only. It does not check external
systems, which have not been integrated. Stop the server with Ctrl+C before
rebuilding on Windows. `mvn test` runs tests without packaging.

For another port, pass `--server.port=8082` to the JAR and adjust the URL.

## GitHub webhook

Endpoint: `POST /webhook/github` with content type `application/json`.

The controller limits the raw request body to 1 MiB. The service validates the
HMAC SHA-256 signature over those exact bytes before parsing any issue data or
trusting the event. It uses a constant-time comparison for the digest.
Required headers: `X-Hub-Signature-256`, `X-GitHub-Event` and
`X-GitHub-Delivery` (UUID). It accepts only the configured repository,
the `issues` event, the `labeled` action, the exact `ai-ready` label and an
open issue (not a pull request).

| HTTP status | Response status | Meaning |
| --- | --- | --- |
| 202 | accepted | Valid trigger recorded; no AI work performed yet. |
| 200 | ignored | Other event, action, label or closed issue. Signed ping is ignored successfully. |
| 200 | duplicate | Delivery ID or issue number was already accepted. |
| 400 | invalid_event | Missing or malformed event metadata or issue payload. |
| 401 | invalid_signature | Signature absent, malformed or incorrect. |
| 403 | repository_not_allowed | Labeled issue belongs to a different repository. |
| 413 | payload_too_large | Body exceeds the 1 MiB limit. |
| 415 | (framework response) | Content type is not JSON. |
| 503 | not_configured | Webhook configuration is missing or invalid. |
| 503 | capacity_reached | In-memory trigger registry has reached 10,000 issues. |

Duplicate protection is thread-safe for one application instance and one target
repository. It covers the delivery ID and issue number; a repeated label on
the same issue will not retrigger during this process lifetime. Registry entries
are lost at restart. Future phases must check GitHub branch/PR state or durable
storage before making changes. No automated code execution or persistent queue
exists in Phase 2. The service logs accepted repository, issue number and
delivery ID only, not raw issue text, signatures or secrets.

### Local test (PowerShell on Windows)

Stop the Phase 1 server first if it is using port 8081. In the root of the
updated project, set **test-only** values and run the JAR:

```powershell
$env:GITHUB_WEBHOOK_SECRET = "local-test-secret"
$env:GITHUB_REPOSITORY_OWNER = "YasmineMahmoud"
$env:GITHUB_REPOSITORY_NAME = "db-sentinel"
mvn clean verify
java -jar devagent-app/target/devagent-app-0.2.0.jar --server.address=127.0.0.1
```

These example values configure a simulated test repository. They do not require
GitHub account access, a personal access token or an Anthropic API key.

Open a **second PowerShell terminal** in the same project folder; set the same
variables (environment variables are local to each terminal process):

```powershell
$env:GITHUB_WEBHOOK_SECRET = "local-test-secret"
$env:GITHUB_REPOSITORY_OWNER = "YasmineMahmoud"
$env:GITHUB_REPOSITORY_NAME = "db-sentinel"
.\scripts\test-webhook.ps1
```

On a fresh application run, the test generates a valid signature and sends the
same simulated issue event twice. Expected output:

```text
Request 1: HTTP 202 {"status":"accepted"}
Request 2: HTTP 200 {"status":"duplicate"}
```

Running it again without restarting returns duplicate for both requests because
it uses the same simulated issue number. This test does not touch GitHub.

### Real GitHub webhook (optional integration test)

Only configure a webhook on a repository you own or administer. Use a trusted
HTTPS endpoint or temporary HTTPS forwarding setup that can reach the local
service without modifying the signed body. GitHub cannot reach your machine's
localhost directly. Keep the application bound to loopback for a local tunnel;
do not expose an unauthenticated endpoint or unrelated local services.

1. Configure the application with the actual repository owner/name and a newly
   generated strong random webhook secret via secure environment variables.
   The local test secret above is not suitable for a real webhook.
2. In the target repository, open Settings > Webhooks > Add webhook.
3. Enter the public HTTPS URL ending in `/webhook/github`, choose
   `application/json`, and set the same secret.
4. Select individual events, then enable Issues. Keep SSL verification enabled.
5. Create an `ai-ready` label and add it to an open test issue.
6. Review the webhook's recent deliveries for HTTP 202 and the local application
   log for the accepted trigger. A redelivery should return HTTP 200 duplicate.
   A successful ping only verifies connectivity/signing, not agent execution.
7. Disable the webhook and shut down temporary forwarding when testing is done.

Reference: [GitHub webhook signature verification](https://docs.github.com/en/webhooks/using-webhooks/validating-webhook-deliveries)
and [webhook best practices](https://docs.github.com/en/webhooks/using-webhooks/best-practices-for-using-webhooks).

No real webhook is configured or tested by the local Maven suite.

## Implementation roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 1 | Maven foundation, Spring Boot, health endpoint and tests | Implemented |
| 2 | GitHub webhook, signature validation and event filtering | Implemented |
| 3 | GitHub issue, repository listing, searching and reading | Planned |
| 4 | Custom MCP server, tools and client | Planned |
| 5 | Claude reasoning, structured changes and controlled tool loop | Planned |
| 6 | Validate changes, create branch, commit and pull request | Planned |
| 7 | End-to-end tests, architecture documentation and demo | Planned |

V1 will support a configured Java/Maven repository only. It will not execute
generated code or merge its own PR. Credentials must remain outside Git.
Future integrations include Azure DevOps and RTC, isolated build/test execution,
repair loops, execution history, and a dashboard. No database, frontend,
Docker, AI framework or CI/CD workflow is required for Phase 2.

The .env.example documents the environment variables. Spring Boot does not
automatically load a .env file. Supply real environment variables or appropriate
secret-manager values; never commit credentials.
