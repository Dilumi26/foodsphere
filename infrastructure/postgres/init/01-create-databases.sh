#!/bin/bash
# Creates one database and one login per service (ADR 0007).
# Postgres runs this only when its data volume is empty (the first start).
set -euo pipefail

# create_service_database <database> <login> <password>
create_service_database() {
  local db="$1" login="$2" password="$3"
  echo "Creating database ${db} owned by login ${login}"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
       -v db="$db" -v login="$login" -v password="$password" <<'EOSQL'
CREATE ROLE :"login" LOGIN PASSWORD :'password';
CREATE DATABASE :"db" OWNER :"login";
REVOKE CONNECT, TEMPORARY ON DATABASE :"db" FROM PUBLIC;
EOSQL
}

create_service_database users_db         user_service         "${USERS_DB_PASSWORD:?USERS_DB_PASSWORD is not set}"
create_service_database orders_db        order_service        "${ORDERS_DB_PASSWORD:?ORDERS_DB_PASSWORD is not set}"
create_service_database payments_db      payment_service      "${PAYMENTS_DB_PASSWORD:?PAYMENTS_DB_PASSWORD is not set}"
create_service_database deliveries_db    delivery_service     "${DELIVERIES_DB_PASSWORD:?DELIVERIES_DB_PASSWORD is not set}"
create_service_database reviews_db       review_service       "${REVIEWS_DB_PASSWORD:?REVIEWS_DB_PASSWORD is not set}"
create_service_database notifications_db notification_service "${NOTIFICATIONS_DB_PASSWORD:?NOTIFICATIONS_DB_PASSWORD is not set}"
create_service_database ai_db            ai_service           "${AI_DB_PASSWORD:?AI_DB_PASSWORD is not set}"

# pgvector stores the AI embeddings. Only a superuser may create this extension.
echo "Enabling pgvector in ai_db"
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname ai_db \
     -c "CREATE EXTENSION IF NOT EXISTS vector;"
