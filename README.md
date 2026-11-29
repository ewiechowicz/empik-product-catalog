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

## Verified implementation status

- Backend domain model, Flyway migrations, category inheritance, product CRUD, completeness, ACTIVE validation and optimistic locking are implemented.
- Frontend product list, URL-backed filters and pagination, details and create/edit forms are implemented.
- Category changes remove attribute values that are no longer applicable.
- Authentication and authorization are out of scope.
- Bulk attribute updates and the 200,000-product generator are not implemented in the delivered state.

## Verification status

- Frontend production build: passed.
- Frontend lint: passed with one React set-state-in-effect warning.
- Backend Maven package with tests skipped: passed.
- Docker Compose configuration syntax: passed.
- Full Testcontainers suite and complete Docker runtime smoke test were not conclusively completed within the time-bounded verification window.

## Architectural decisions and trade-offs

- Offset pagination is used for the initial implementation; keyset pagination can replace it for very large datasets.
- Category inheritance is resolved dynamically along the parent chain.
- Category changes remove obsolete attribute values to preserve the ACTIVE invariant without stale values.
- Typed values use type-specific columns and backend validation.
- Optimistic locking uses JPA `@Version`; stale updates return HTTP 409.

## AI usage

AI assistance was used for project scaffolding, migrations, backend implementation and React UI implementation. Corrections were required for MySQL key length, JPA mapping, category lazy loading, strict TypeScript/MUI types and infrastructure retries. No unverified test or build result is represented as passed.
