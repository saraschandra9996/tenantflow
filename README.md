# TenantFlow — Enterprise Workflow SaaS Platform

A multi-tenant SaaS platform for enterprise workflow / request management
— the kind of system behind a ServiceNow ticket, a Workday request, or a
Salesforce case. Built as a portfolio project to demonstrate production-style
backend engineering: strict tenant isolation, JWT security, event-driven
services, and idempotent Kafka messaging.

**Stack:** Java 17 · Spring Boot 3.3.5 · Spring Cloud Gateway · Spring
Security + OAuth2 Resource Server + JWT (jjwt) · Spring Data JPA ·
PostgreSQL 16 · Redis 7 · Apache Kafka (KRaft) · Flyway · Lombok ·
JUnit 5 / Mockito / Testcontainers · Micrometer + OpenTelemetry ·
Docker Compose · Maven multi-module · GitHub Actions CI

## Architecture

```mermaid
flowchart LR
    Client --> GW[Gateway :8080\nJWT + tenant propagation\nper-tenant rate limit]
    GW --> Auth[auth-service :8081\nregister / login / refresh]
    GW --> Tenant[tenant-service :8082\nprovisioning, Redis cache]
    GW --> Workflow[workflow-service :8083\nWorkItem state machine, SLA]
    GW --> Usage[usage-service :8085\nmetering]
    Workflow -->|workflow.created / .updated| Kafka[Apache Kafka]
    Tenant -->|tenant.created| Kafka
    Kafka --> Notify[notification-service :8084\nretry + DLQ]
    Kafka --> Usage
    Tenant --> Redis[(Redis)]
    Auth & Tenant & Workflow & Usage --> PG[(PostgreSQL 16\none DB per service)]
```

See [ARCHITECTURE.md](ARCHITECTURE.md) for the service map, data model,
tenancy model, security, event flow, and failure modes.

## Services

| Service | Port | Responsibility |
|---|---|---|
| `gateway` | 8080 | Single entry point, JWT validation, `tenant_id` claim → `X-Tenant-ID`, per-tenant rate limiting, CORS |
| `auth-service` | 8081 | Register / login / refresh, BCrypt, JWT access (15 min) + refresh (7 d), roles `TENANT_ADMIN` / `MANAGER` / `USER` |
| `tenant-service` | 8082 | Tenant provisioning (FREE / PRO / ENTERPRISE), Redis-cached lookups, publishes `tenant.created` |
| `workflow-service` | 8083 | WorkItem CRUD, state machine, SLA, tenant isolation, publishes `workflow.*` with idempotency keys |
| `notification-service` | 8084 | Kafka consumer for `workflow.*` and `tenant.created`, retry + DLQ, deduped delivery |
| `usage-service` | 8085 | Kafka consumer metering workflow events per tenant/month, `GET /usage/{tenantId}` |
| `common` | — | `TenantContext`, tenant filter, `ApiResponse`, exception handler, audit base, Kafka event DTOs, idempotency utility |

## Quickstart

Prerequisites: JDK 17, Maven 3.9+, Docker + Docker Compose.

```bash
# 1. Build everything
mvn -q -DskipTests package

# 2. Start Postgres, Redis, Kafka and all services
docker compose up --build

# 3. Or run one service locally (infra only)
docker compose up -d postgres redis kafka
mvn -pl workflow-service -am spring-boot:run
```

Set `JWT_SECRET` in production — the default in `application.yml` is
dev-only (min. 32 bytes for HS256).

## API walkthrough

All calls go through the gateway at `http://localhost:8080`.

```bash
# 1. Register a user in the tenant (tenant slug "acme" — create the
#    tenant record in step 3 once you have a token)
curl -X POST localhost:8080/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"tenantId":"acme","email":"saras@acme.example","password":"ChangeMe123!","fullName":"Saras Chandra","role":"TENANT_ADMIN"}'

# 2. Log in and save the token
TOKEN=$(curl -s -X POST localhost:8080/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"tenantId":"acme","email":"saras@acme.example","password":"ChangeMe123!"}' \
  | python3 -c 'import sys,json; print(json.load(sys.stdin)["data"]["accessToken"])')

# 3. Create the tenant (authenticated)
curl -X POST localhost:8080/tenants \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Acme Corp","slug":"acme","plan":"PRO"}'

# 4. Create a work item (gateway copies tenant_id from the JWT into X-Tenant-ID)
curl -X POST localhost:8080/workflows \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: acme-req-001' \
  -d '{"title":"VPN access for new hire","description":"Contractor needs VPN","type":"REQUEST","priority":"HIGH","assigneeEmail":"it@acme.example"}'

# 5. Move it through the state machine: DRAFT -> SUBMITTED -> IN_PROGRESS -> RESOLVED -> CLOSED
curl -X POST localhost:8080/workflows/<WORK_ITEM_ID>/transition \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"targetStatus":"SUBMITTED"}'

# 6. List this tenant's items (paginated, filterable by status / assignee)
curl "localhost:8080/workflows?status=SUBMITTED&page=0&size=20" \
  -H "Authorization: Bearer $TOKEN"

# 7. Check monthly usage for the tenant
curl localhost:8080/usage/acme \
  -H "Authorization: Bearer $TOKEN"

# 8. Try a cross-tenant read — same UUID, different tenant token — and get a 404
#    (see TenantIsolationTest for the automated version of this proof)
```

## Design decisions

- **Shared-DB, shared-schema multi-tenancy** (every row carries
  `tenant_id`), not one database per tenant. It keeps provisioning cheap
  and operations simple at this scale, and isolation is enforced in
  three layers: `TenantContext.requireTenantId()`, `…AndTenantId`
  repository methods, and a Hibernate `@Filter`. Database-per-tenant is
  the right move only when tenants demand physical separation or
  per-tenant backup/restore — see ARCHITECTURE.md.
- **JWT, not sessions.** Stateless auth scales horizontally with no
  shared session store; short-lived access tokens (15 min) + rotating
  refresh tokens (7 d) limit the blast radius of a leak. The
  `tenant_id` claim is the tenant identity — the gateway never trusts a
  client-supplied `X-Tenant-ID` header.
- **Kafka with idempotency, not a distributed transaction.** Workflow
  writes commit to Postgres, then publish an event with an
  `idempotency-key` header; consumers dedupe on that key, producers are
  idempotent (`enable.idempotence=true`, `acks=all`). A redelivery can
  never double-notify or double-count. The known gap — a crash between
  the DB commit and the publish — is documented in ARCHITECTURE.md
  with the transactional-outbox fix.
- **Database-per-service.** Each service owns its Postgres database;
  services communicate only over HTTP (via the gateway) and Kafka
  events, never by sharing tables.
- **SLA is derived, not stored as a rule.** Priority → SLA duration
  (`CRITICAL` 4 h, `HIGH` 24 h, `MEDIUM` 72 h, `LOW` 120 h) is computed
  at creation, so the due time is always consistent with the priority
  that was set.

## Tests

```bash
mvn test                                   # unit tests: state machine, JWT, tenant isolation, usage dedupe
mvn -Dtest=WorkflowIntegrationTest verify -pl workflow-service -am   # Testcontainers + real Postgres 16 (needs Docker)
```

Key tests:

- `TenantIsolationTest` — cross-tenant read returns 404; no tenant in context fails fast.
- `WorkItemStateMachineTest` — happy path `DRAFT → … → CLOSED`, illegal transitions rejected, `RESOLVED` can reopen.
- `JwtServiceTest` — access token carries `tenant_id` / `role`; refresh tokens are distinguishable.
- `TenantServiceTest` — provisioning publishes `tenant.created`; duplicate slugs rejected.
- `UsageServiceTest` — a redelivered Kafka event is counted once.
- `WorkflowIntegrationTest` — boots against a real PostgreSQL 16 container with Flyway migrations.

## Observability

Every service exposes Spring Actuator (`/actuator/health`, `/actuator/info`,
`/actuator/prometheus`) with Micrometer metrics tagged by application.
Workflow-service also wires the OpenTelemetry tracing bridge with
100% sampling in dev (`management.tracing.sampling.probability=1.0`);
point `OTEL_EXPORTER_OTLP_ENDPOINT` at a collector in production.

## Scaling notes

- Stateless services: scale any service horizontally behind the gateway;
  the only shared state is Postgres, Redis, and Kafka.
- Kafka partitioning is keyed by `tenant_id`, so events for one tenant
  stay ordered while different tenants process in parallel.
- Per-tenant rate limiting at the gateway (Redis-backed) stops one
  noisy tenant from starving the others.
- The next steps at real scale are in ARCHITECTURE.md: transactional
  outbox, Redis-backed dedupe sets, and a service registry / discovery.

## Resume bullets (generic phrasing — no employer claims)

- Built multi-tenant SaaS platform with Spring Boot microservices, Spring Cloud Gateway, OAuth2/JWT, Kafka, PostgreSQL, and Redis.
- Designed shared-schema tenancy with three-layer isolation (tenant context, tenant-scoped repositories, Hibernate filter) and proved cross-tenant access is blocked with automated tests.
- Implemented event-driven workflow engine with a validated state machine, SLA calculation, and idempotent Kafka publishing/consumption with retry and dead-letter handling.
- Added per-tenant usage metering for plan limits/billing and per-tenant rate limiting at the gateway.
