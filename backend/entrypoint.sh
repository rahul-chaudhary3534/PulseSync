#!/bin/sh
set -e

# Convert PaaS DATABASE_URL (postgres:// or postgresql://user:pass@host:port/db)
# into Spring Boot datasource properties if SPRING_DATASOURCE_URL is not explicitly set.
if [ -n "$DATABASE_URL" ] && [ -z "$SPRING_DATASOURCE_URL" ]; then
  stripped="${DATABASE_URL#postgres://}"
  stripped="${stripped#postgresql://}"

  creds="${stripped%%@*}"
  host_and_db="${stripped#*@}"

  if [ "$creds" != "$stripped" ]; then
    DB_USER="${creds%%:*}"
    DB_PASS="${creds#*:}"
    export SPRING_DATASOURCE_USERNAME="${SPRING_DATASOURCE_USERNAME:-$DB_USER}"
    export SPRING_DATASOURCE_PASSWORD="${SPRING_DATASOURCE_PASSWORD:-$DB_PASS}"
  fi

  export SPRING_DATASOURCE_URL="jdbc:postgresql://${host_and_db}"
fi

exec java -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -jar /app/app.jar
