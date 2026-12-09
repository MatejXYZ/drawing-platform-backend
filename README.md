# Painting Server

Spring Boot backend for storing and managing branched painting histories.

## Requirements

- Java 25
- Docker with Docker Compose

A separate Gradle installation isn't needed. Use the included wrapper.

## DB

Start PostgreSQL:

```bash
docker compose up -d
```

Stop it:

```bash
docker compose down
```

DB data is stored in Docker volume.

## Running the application

Run Gradle boot (with DB running):

```bash
./gradlew bootRun
```

## Environments

Currently, DEV uses `painting` for db, username and password. `src/main/resources/application.properties` match Postgres config in `compose.yml` on `localhost:5432`.

Override when needed using `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`. Keep secrets in local environment variables.

## DB migrations

Flyway applies migrations from `src/main/resources/db/migration` on application startup. Create a new one for each database schema change. Hibernate only validates the schema.

## Tests

Run tests:

```bash
./gradlew test
```

Docker must be running. Integration tests use a separate PostgreSQL instance provided by Testcontainers. The development database does not need to be running.
