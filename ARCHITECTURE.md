# TenantFlow — Architecture

## Service map

| Service | Port | DB | Reads from | Publishes / consumes |
|---|---|---|---|---|
| gateway | 8080 | — | JWT | Routes + tenant propagation + rate limit |
| auth-service | 8081 | `tenantflow_auth` | — | — |
| tenant-service | 8082 | `tenantflow_tenant` | Redis (tenant cache) | Publishes `tenant.created` |
| workflow-service | 8083 | `tenantflow_workflow` | — | Publishes `workflow.created`, `workflow.updated` |
| notification-service | 8084 | — | Kafka | Consumes `workflow.*`, `tenant.created` |
| usage-service | 8085 | `tenantflow_usage` | Kafka | Consumes `workflow.*` |

## Data model

- **users** (`auth-service`): `id, tenant_id, email, password_hash (BCrypt), full_name, role, enabled`. Unique on `(tenant_id, email)` — the same email can exist in different tenants.
- **tenants** (`tenant-service`): `id, slug (unique), name, plan (FREE/PRO/ENTERPRISE), status (ACTIVE/SUSPENDED/PENDING)`.
- **work_items** (`workflow-service`): `id, tenant_id, title, description, type (INCIDENT/REQUEST/TASK/CHANGE), priority, status, assignee_email, sla_due_at, idempotency_key (unique)`. Indexes on `(tenant_id, status)`, `(tenant_id, assignee_email)`, `sla_due_at`.
- **tenant_usage** (`usage-service`): `id, tenant_id, month (yyyy-MM), event_type, count`. Unique on `(tenant_id, month, event_type)`; increments are a single atomic `UPDATE … SET count = count + 1`.

Every table carries `created_at / updated_at / created_by / updated_by`
via the `AuditableEntity` mapped superclass.

## Tenancy

Shared-DB, shared-schema: every tenant-scoped row carries `tenant_id`.

Isolation is enforced in three layers, so a bug in any one layer does not
become a leak:

1. **Context** — `TenantContextFilter` (common) extracts `X-Tenant-ID`
   into a `ThreadLocal`; `TenantContext.requireTenantId()` fails fast
   when it is absent, and the filter clears it in a `finally` block so
   pooled threads never leak a tenant.
2. **Repository** — every workflow query is `findByIdAndTenantId` /
   `findByTenantId…`. There is no unscoped `findById` in the service
   layer. A cross-tenant read returns 404, not 403, so a caller cannot
   probe whether another tenant's record exists.
3. **Hibernate filter** — `WorkItem` declares `@FilterDef("tenantFilter")`
   (`tenant_id = :tenantId`), enabled on the session in `WorkItemService.list()`.

Trust boundary: only the gateway sets `X-Tenant-ID`, and only from the
validated JWT's `tenant_id` claim (`TenantPropagationFilter` overwrites
any client-supplied value). Downstream services re-validate the JWT
themselves (OAuth2 Resource Server, same HS256 secret).

**Why not database-per-tenant?** Provisioning a database per tenant is
expensive and makes cross-tenant operations (reporting, migrations)
hard. Shared-schema is the right default for a SaaS with many small
tenants; move to database-per-tenant (or schema-per-tenant) only when a
tenant contractually requires physical separation.

## Security

- Stateless, no sessions or cookies. BCrypt (cost 12) for passwords.
- JWT: HS256, access 15 min, refresh 7 days, claims `tenant_id`,
  `email`, `role`, `token_type`. Same secret verifies the token in the
  gateway and in every downstream service (OAuth2 Resource Server).
- Roles: `TENANT_ADMIN` (manage users in own tenant), `MANAGER`,
  `USER`. Role checks are enforced at the service layer; the JWT role
  claim is the source of truth.
- Secrets come from env (`JWT_SECRET`, `DB_PASSWORD`); the values in
  `application.yml` are dev-only defaults and must be replaced.
- Known gaps (documented, not hidden): refresh tokens are validated as
  JWTs rather than stored hashed rotation records; the notification /
  usage dedupe sets are in-memory rather than Redis-backed. Both are
  flagged `TODO`/noted in code for the production hardening pass.

## Event flow

```
create tenant ──► tenant.created ──► notification (welcome)
                                    └─► usage (initialise metering)

create / transition work item ──► workflow.created / workflow.updated
                                    ├─► notification (deduped by idempotency-key, retry + DLQ)
                                    └─► usage (atomic increment, deduped by idempotency-key)
```

- Producers are idempotent (`enable.idempotence=true`, `acks=all`),
  partitioned by `tenant_id` (key), so one tenant's events stay ordered.
- Consumers dedupe on the `idempotency-key` header / event field.
- Notification consumer uses `@RetryableTopic` (4 attempts, 1 s → 2 s → 4 s
  backoff) then a dead-letter topic (`<topic>-dlt`) — a poison message
  never blocks a partition.
- Topics are auto-created in the dev compose setup (`KAFKA_AUTO_CREATE_TOPICS_ENABLE=true`);
  in production, create them explicitly with the required partitions and
  replication factor.

## Failure modes

| Failure | Behaviour |
|---|---|
| Kafka down on workflow write | DB write succeeds, publish fails — the event is lost. **Known gap:** fix with the transactional outbox pattern (write the event row in the same DB transaction, relay it asynchronously). |
| Kafka redelivery | Consumers dedupe on idempotency key; producers are idempotent. No double-notify / double-count. |
| Redis down | Tenant lookups fall back to Postgres (cache-aside: a cache miss reads the DB). No hard dependency on Redis for correctness. |
| Postgres down | Service health goes red; gateway still serves 503s from other services. No cross-service DB coupling, so one outage does not cascade. |
| Poison Kafka message | Notification consumer retries with backoff, then DLQ; the partition keeps moving. |
| Invalid state transition | 409 `INVALID_STATE` with the allowed targets in the message. |
| Cross-tenant access | 404 (indistinguishable from "not found"). |
| Token expiry | 401; client uses the refresh token for a new access token. |

## Scaling notes

- All services are stateless — scale horizontally; shared state lives
  only in Postgres, Redis, and Kafka.
- Add a service registry (Eureka / Consul) and replace the gateway's
  static `http://localhost:…` URIs with `lb://service-name` when
  running more than one instance per service.
- Partition Kafka by `tenant_id` (already the message key) and scale
  consumers by increasing partitions and consumer concurrency.
- Move the dedupe sets to Redis (SET with TTL) and refresh-token
  records to a hashed store before production.
- For multi-region: Postgres logical replication per service DB, Kafka
  MirrorMaker 2, and a global Redis — out of scope for this project.
