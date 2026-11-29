# Empik Product Catalog

Product Information Management (PIM) application for an e-commerce catalog.

## Current status

Milestone 0 — verified application skeleton.

- Java 21 / Spring Boot / Maven Wrapper
- React / TypeScript / Vite
- Material UI, TanStack Query and React Router
- MySQL 8.4 with Flyway
- Docker Compose for MySQL, backend and frontend

## Prerequisites

- Docker Desktop
- Java 21 only for local backend development without Docker
- Node.js 24 only for local frontend development without Docker

## Configuration

Copy `.env.example` to `.env` and replace the example credentials:

```bash
cp .env.example .env
```

The `.env` file is ignored by Git. Never commit real credentials.

## Start the complete application

```bash
export PATH="/Applications/Docker.app/Contents/Resources/bin:$PATH"
docker compose up -d --build
```

Applications:

- Frontend: http://127.0.0.1:5173
- Backend health: http://127.0.0.1:8080/api/health
- Frontend proxy health: http://127.0.0.1:5173/api/health
- MySQL: `127.0.0.1:3306`

Docker publishes database and application ports only on localhost.

## Verify services

```bash
docker compose ps
curl http://127.0.0.1:8080/api/health
curl http://127.0.0.1:5173/api/health
docker compose exec -T mysql sh -lc 'mysql -h 127.0.0.1 -u "$MYSQL_USER" -p"$MYSQL_PASSWORD" -D "$MYSQL_DATABASE" -e "SELECT 1;"'
```

## Backend development

```bash
cd backend
./mvnw test
./mvnw package
./mvnw spring-boot:run
```

Flyway migrations are in `backend/src/main/resources/db/migration`.

## Frontend development

```bash
cd frontend
npm install
npm run dev
npm run build
npm run lint
```

The Vite development server proxies `/api` to `http://localhost:8080`.

## Stop the application

```bash
docker compose down
```

Use `docker compose down -v` only when intentionally deleting the persistent MySQL volume.

## Architecture decisions

- MySQL 8.4 is the database and named volume `mysql-data` provides persistence.
- Flyway validates and applies migrations on backend startup.
- Spring Data JPA with Hibernate is configured with `ddl-auto=validate` to keep schema changes explicit.
- Nginx serves the built frontend and proxies `/api` to the backend container.
- Backend and frontend use Docker health/startup dependencies; the database health check gates backend startup.

## Scope

Authentication, authorization and product domain functionality are intentionally not implemented in this milestone.
