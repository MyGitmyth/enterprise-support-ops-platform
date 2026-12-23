# Enterprise Support Ops Platform

[![Verification](https://github.com/MyGitmyth/enterprise-support-ops-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/MyGitmyth/enterprise-support-ops-platform/actions/workflows/ci.yml)

An independent Java 21 / Spring Boot and React portfolio project for enterprise incident response, role-based access, simulated transaction failures, troubleshooting and audit trails. All accounts, incidents and transactions are fictional. It is not a copy of any employer's application.

**[Open the interactive browser lab](https://mygitmyth.github.io/enterprise-support-ops-platform/)** (available after successful Pages deployment). The hosted build uses deterministic in-memory JavaScript, not a hosted Java server or real authentication. The Docker mode connects the same React interface to real Spring Boot services, MySQL and Redis.

## Running console (actual Java backend)

![SupportOps React console exercising a synthetic timeout against the real Java services in Docker](docs/live-demo.png)

Captured during the [Docker integration run](https://github.com/MyGitmyth/enterprise-support-ops-platform/actions/runs/51320649930), using actual Spring Boot APIs, MySQL and Redis. The transaction latency and service-health numbers displayed in the console are simulated; the separate [measured smoke-test results](docs/integration-results.json) record the observed 50 concurrent summary reads at concurrency 8. The historical CI run's Compose job passed; its Java metrics test required a subsequent test-configuration correction.

## Architecture

```mermaid
flowchart LR
    U[React operations console] --> N[Nginx API routing]
    N --> I[Spring Boot incident API]
    N --> M[Spring Boot monitoring API]
    I --> DB[(MySQL: users, incidents, audit)]
    I --> R[(Redis aggregate cache)]
    I --> J[JWT issuer]
    J -. Signed JWT .-> M
    M --> S[Deterministic fault scenarios]
    M --> P[Micrometer / Prometheus metrics endpoint]
```

## Try the incident response lab

1. In the overview, simulate a transaction processor timeout. The transaction sample changes to FAILED/RETRYING and the service is DEGRADED.
2. Report the incident from the failed-transaction panel.
3. Move OPEN → INVESTIGATING, with a note.
4. Close the detail panel and recover the simulated dependency. Return to the incident queue and move INVESTIGATING → RESOLVED.
5. Review the immutable-by-API audit entries and test the viewer role, which cannot write.
6. In admin mode, view fictional user accounts and create viewer or analyst accounts.

The displayed service latency/error percentages are deterministic scenario inputs, **not measurements of actual services**. Real Micrometer process metrics and scenario counters are available in local mode.

## Run locally (real Java services)

Prerequisites: Docker with Compose v2, Python 3 for the local environment generator.

```bash
git clone https://github.com/MyGitmyth/enterprise-support-ops-platform.git
cd enterprise-support-ops-platform
python scripts/init_env.py
docker compose up --build -d
docker compose ps
```

After the services start, open `http://127.0.0.1:8080` **on the same computer running Docker**. Use the locally generated `OPS_DEMO_PASSWORD` in .env with `analyst`, `viewer`, or `admin`. The .env file is ignored by Git and never needs to be shared. Existing database accounts retain their initial passwords; do not regenerate the file against an existing deployment.

`docker compose down` stops the environment without deleting the database volume. `docker compose down -v` destroys the fictional persisted database; use only when intentionally resetting this isolated lab.

## Engineering highlights

- Two independently deployable Spring Boot JVM services with isolated responsibilities and a plain Java domain module.
- Spring Security bearer JWT signature, issuer, expiration, audience and role checks. BCrypt hashes are stored in MySQL; no passwords or tokens are returned in user listings. The operator sets a shared random secret.
- Parameterized JDBC statements, transactional incident and audit writes, version-based conditional updates to prevent stale edits, bounded inputs and explicit lifecycle rules.
- Redis-backed aggregate count cache, 60-second TTL, invalidated after successful write; cache consistency is best-effort, not a distributed transactional guarantee.
- Actuator health endpoints, authenticated Prometheus metrics, structured scenario events, synthetic transaction traces.
- React incident queue, overview, role preview, service fault/recovery and user management.
- Docker Compose, reference Kubernetes manifests, a Postman collection and local JMeter summary-read plan.
- Python/Pandas/NumPy synthetic data quality ETL, duplicate detection, invalid-row quarantine counts and service-level summaries.

## APIs

| Method | Route | Role |
|---|---|---|
| POST | /api/auth/login | public (local only) |
| GET | /api/incidents, /api/incidents/summary | authenticated |
| POST | /api/incidents | analyst/admin |
| PATCH | /api/incidents/{id}/status | analyst/admin |
| GET | /api/incidents/{id}/audit | authenticated |
| GET | /api/monitor | authenticated |
| POST | /api/monitor/scenario | analyst/admin |
| GET/POST | /api/users | admin |

## Verification and evidence

```bash
mvn -B verify
cd web && npm install && npm test && npm run build
```

GitHub Actions runs Java domain and Spring API tests, React behavior tests and browser end-to-end scenarios, Python data quality tests, then authenticates against the **actual Docker services**. The Compose script verifies MySQL incident persistence after restart, Redis materialization and eviction, cross-service bearer authorization, negative permissions, invalid/stale edits, audit integrity and a small 50-request concurrent read smoke. Inspect the [CI results](https://github.com/MyGitmyth/enterprise-support-ops-platform/actions) and measured artifacts; do not infer simulated metrics or throughput from screenshots.

Run `python tests/compose_smoke.py` only on a disposable local stack with .env generated. The script creates synthetic incidents and restarts the incident and web services. It is not a production benchmark.

## Deployment examples and limitations

- Kubernetes manifests in [deploy/k8s](deploy/k8s) are reference configuration, **not a verified cluster deployment**.
- Import [the Postman collection](postman/SupportOps.postman_collection.json), set baseUrl and the private local password, then run Login as analyst. Do not export live tokens/passwords.
- [JMeter plan](tests/summary-load.jmx): run with JMeter 5.6.3 against the disposable local stack, passing a short-lived *local demo* bearer token using `-Jtoken`. The plan is supplied for reproducibility; see CI evidence before making any JMeter performance claim.
- ETL: install pandas and numpy, then `cd analytics && python -m unittest -v && python report.py`. A sample fixture produces 8 input rows, 1 duplicate, 2 invalid rows and 5 accepted rows.
- The monitor simulator is process-local, single replica. It is not a real transaction processor or Splunk integration. There is no real customer data or payment system.
- Local accounts and shared HMAC signing key are for a reference lab; no MFA, SSO, TLS termination, centralized key rotation, login rate limiting or production hardening. Do not expose the stack to the internet or enter employer data. The browser preview has no genuine authentication.

## Contributing

Fork the project, open a focused pull request with synthetic fixtures and tests, and explain limitations. Do not share credentials or private company data.

MIT licensed.
