#!/bin/sh
# One database per service (database-per-service pattern) on the shared
# Postgres instance. Each service's Flyway migrations run against its own DB.
set -e
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<'EOSQL'
CREATE DATABASE tenantflow_auth;
CREATE DATABASE tenantflow_tenant;
CREATE DATABASE tenantflow_workflow;
CREATE DATABASE tenantflow_usage;
EOSQL
