# Painting Server

Spring Boot backend for storing and managing branched painting histories.

**Work in progress.** Fork creation is implemented, but continuing forked paintings is unfinished. A TypeScript frontend is planned.

The [API contract](docs/openapi.yaml) includes both implemented and planned endpoints.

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

Set `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in your shell. For Google login, configure the redirect URI `http://localhost:8080/login/oauth2/code/google`.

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
GOOGLE_CLIENT_ID=test-client GOOGLE_CLIENT_SECRET=test-secret ./gradlew test
```

Docker must be running. Integration tests use a separate PostgreSQL instance provided by Testcontainers. The development database does not need to be running.
