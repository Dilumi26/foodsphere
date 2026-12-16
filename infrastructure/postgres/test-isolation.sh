#!/bin/bash
# Verifies task 1.6: each service login opens its own database and is refused on every other one.
# Run inside the Postgres container (see infrastructure/postgres/README.md).
set -uo pipefail

services=(
  "users_db         user_service         USERS_DB_PASSWORD"
  "orders_db        order_service        ORDERS_DB_PASSWORD"
  "payments_db      payment_service      PAYMENTS_DB_PASSWORD"
  "deliveries_db    delivery_service     DELIVERIES_DB_PASSWORD"
  "reviews_db       review_service       REVIEWS_DB_PASSWORD"
  "notifications_db notification_service NOTIFICATIONS_DB_PASSWORD"
  "ai_db            ai_service           AI_DB_PASSWORD"
)
failures=0

for own in "${services[@]}"; do
  read -r own_db login password_var <<<"$own"
  password="${!password_var}"
  for target in "${services[@]}"; do
    read -r db _ _ <<<"$target"
    output=$(PGPASSWORD="$password" psql -h 127.0.0.1 -U "$login" -d "$db" -tAc 'SELECT 1' 2>&1)
    if [ "$db" = "$own_db" ]; then
      [ "$output" = "1" ] && result=PASS || result=FAIL
      echo "$result  $login -> $db  (expected: allowed)"
    else
      # Must be refused for the right reason, not a wrong password or a typo.
      echo "$output" | grep -q "permission denied for database" && result=PASS || result=FAIL
      echo "$result  $login -> $db  (expected: permission denied)"
    fi
    [ "$result" = FAIL ] && { failures=$((failures + 1)); echo "      $output"; }
  done
done

# ai_service can use pgvector in its own database.
output=$(PGPASSWORD="$AI_DB_PASSWORD" psql -h 127.0.0.1 -U ai_service -d ai_db -tAc "SELECT '[1,2,3]'::vector" 2>&1)
[ "$output" = "[1,2,3]" ] && echo "PASS  pgvector works in ai_db" || { echo "FAIL  pgvector: $output"; failures=$((failures + 1)); }

echo
[ "$failures" -eq 0 ] && echo "All checks passed." || echo "$failures check(s) FAILED."
exit "$failures"
