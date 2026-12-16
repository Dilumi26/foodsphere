# PostgreSQL: one database per service

One PostgreSQL container (`pgvector/pgvector:pg17`) hosts a separate database for each service ([ADR 0007](../../docs/adr/0007-database-per-service.md)). [init/01-create-databases.sh](init/01-create-databases.sh) creates each database owned by its own login and revokes `CONNECT` from `PUBLIC`, so a service cannot open another service's database. It also enables pgvector in `ai_db`.

| Database | Login | Password variable |
|---|---|---|
| `users_db` | `user_service` | `USERS_DB_PASSWORD` |
| `orders_db` | `order_service` | `ORDERS_DB_PASSWORD` |
| `payments_db` | `payment_service` | `PAYMENTS_DB_PASSWORD` |
| `deliveries_db` | `delivery_service` | `DELIVERIES_DB_PASSWORD` |
| `reviews_db` | `review_service` | `REVIEWS_DB_PASSWORD` |
| `notifications_db` | `notification_service` | `NOTIFICATIONS_DB_PASSWORD` |
| `ai_db` | `ai_service` | `AI_DB_PASSWORD` |

The superuser password is `POSTGRES_PASSWORD`.

## The init script runs only once

PostgreSQL runs the scripts in `/docker-entrypoint-initdb.d` **only when its data volume is empty**. After changing the script or a password, reset the volume (this deletes local Postgres data):

```bash
docker compose down
docker volume rm foodsphere_postgres-data
docker compose up -d
```

## Test the isolation

[test-isolation.sh](test-isolation.sh) checks that every login opens its own database and gets `permission denied` on each of the others (49 checks), and that pgvector works in `ai_db`. It exits non-zero if any check fails.

With the Compose stack running:

```bash
docker compose cp infrastructure/postgres/test-isolation.sh postgres:/tmp/
docker compose exec postgres bash /tmp/test-isolation.sh
```

Without Compose (PowerShell, from the repository root):

```powershell
docker run -d --name pg-init-test `
  -e POSTGRES_PASSWORD=postgres `
  -e USERS_DB_PASSWORD=users_pw -e ORDERS_DB_PASSWORD=orders_pw `
  -e PAYMENTS_DB_PASSWORD=payments_pw -e DELIVERIES_DB_PASSWORD=deliveries_pw `
  -e REVIEWS_DB_PASSWORD=reviews_pw -e NOTIFICATIONS_DB_PASSWORD=notifications_pw `
  -e AI_DB_PASSWORD=ai_pw `
  -v "${PWD}/infrastructure/postgres/init:/docker-entrypoint-initdb.d:ro" `
  pgvector/pgvector:pg17
docker logs pg-init-test              # wait for "database system is ready to accept connections"
docker cp infrastructure/postgres/test-isolation.sh pg-init-test:/tmp/
docker exec pg-init-test bash /tmp/test-isolation.sh
docker rm -f pg-init-test             # clean up
```
