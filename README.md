# Empik Product Catalog

Product Information Management (PIM) application for an e-commerce catalog.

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
node --test tests/dictionary-api.test.mjs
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
- Bulk attribute updates support explicit product selection and all products matching the current filters. The dictionary picker sets one value per bulk operation.
- A configurable data generator is implemented. Full-scale latency and throughput measurements remain pending.
- Dictionary fields in product forms support single and multiple selections, label restoration when editing, and inline creation. Product filters keep selected values in the URL and resolve their labels after reload. Bulk operations use the same searchable picker.

## Verification status

- Dictionary change: frontend production build and lint passed. The build reports a bundle-size advisory.
- Frontend dictionary API tests: 4 passed using Node.js's built-in test runner with mocked HTTP responses.
- Backend compilation and 6 focused unit tests passed, including the duplicate-insert conflict branch.
- The MySQL dictionary integration tests compiled. Their run was interrupted during Testcontainers startup because the local Docker daemon did not respond.
- Backend Maven package with tests skipped: passed.
- Docker Compose configuration syntax: passed.
- The complete Docker Compose smoke test, browser end-to-end tests and full-scale performance measurements remain pending.

## Architectural decisions and trade-offs

- Offset pagination is used for the initial implementation; keyset pagination can replace it for very large datasets.
- Dictionary search uses 20-value server pages and a 300 ms debounce. Results use stable ordering by value and ID, with an explicit load-more option that also works from the keyboard. Substring search can scan the selected dictionary, so benchmark it on the generated dataset before choosing a different index or search strategy.
- Dictionary creation strips surrounding whitespace and uses the MySQL unique key on dictionary ID and value with a case- and accent-insensitive collation. The database resolves concurrent inserts atomically and duplicate creation returns HTTP 409. The search cache is invalidated after the attempt so the existing value can be selected.
- Category inheritance is resolved dynamically along the parent chain.
- Category changes remove obsolete attribute values to preserve the ACTIVE invariant without stale values.
- Product edits flush attribute deletions before inserting replacements so retained values can reuse their unique keys. Both operations run in one transaction and roll back together if validation fails. This keeps full replacement semantics with an extra flush for products that already have values.
- Typed values use type-specific columns and backend validation.
- Optimistic locking uses JPA `@Version`; stale updates return HTTP 409.

## AI usage

AI assistance was used for project scaffolding, migrations, backend implementation and React UI implementation. Corrections were required for MySQL key length, JPA mapping, category lazy loading, strict TypeScript/MUI types and infrastructure retries. No unverified test or build result is represented as passed.

GitHub Copilot started the autocomplete component and its form integration. Codex completed the Material UI integration, corrected form state to preserve dictionary cardinality and labels, added server-side conflict handling and added focused verification.

Codex diagnosed the Hibernate write order, corrected the replacement transaction, and added MySQL regression coverage for dictionary edits and rollback.
