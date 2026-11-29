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

## Generator scalability verification

Selection is bounded by the inherited attribute pool and includes required
attributes for ACTIVE products. Up to 20 attributes are common to all
categories. Local assignments rotate through the remaining definitions. In
the full profile, each of those 280 definitions is directly assigned to 17
or 18 categories, before inheritance. Small configurations with fewer than
20 applicable attributes generate fewer rows per product. The generator
samples existing IDs from its single generated dictionary. Hikari passes
`rewriteBatchedStatements=true` to Connector/J for both local and Compose
datasources, so prepared insert batches use multi-row SQL without a URL override.

### Measured baseline on Intel macOS Monterey

The small profile generated 100 products and 2,000 attribute values in
6.49 s. The full profile generated 200,000 products, 500 categories at depth
6, 300 definitions, 50,000 dictionary values and 4,000,000 product attribute
values in 259.90 s. The full run used JDBC batch rewriting through a temporary
URL override and the previous attribute distribution, which assigned 49 of
300 definitions. SQL integrity checks passed before and after bulk updates.
These are historical measurements, so they do not establish timings for the
new distribution.

A separate Compose verification of the new configuration generated 500
products, 50 categories, 100 attribute definitions, 1,000 dictionary values
and 10,000 product attribute values in 1.344 s. MySQL recorded 21 INSERT
statements during the run. All 100 definitions were assigned to categories
and used on products. SQL checks found zero integrity violations. The revised
full profile was covered by a distribution regression test without rerunning
the full database benchmark.

On that full dataset, medians of three sequential direct API requests were
426 ms for the first 20-row page, 1,146 ms for the last page, 744 ms for
name search, 543 ms for EAN search, 2,658 ms for name with category and status
filters, 288 ms for a dictionary-value filter, and 54 ms for dictionary
autocomplete. A single filtered bulk update of 2,780 ACTIVE products took
224.41 s with zero failures or skips. Docker had 8 vCPUs and 7.75 GiB RAM.
The allocated Docker disk image grew from 4.01 to 5.78 GiB during verification.

### Synchronous bulk updates

The bulk endpoint runs synchronously in the servlet request and commits one
product at a time. The backend has no separate execution deadline for this
handler. Nginx waits up to 600 seconds between reads from the upstream on
this route, and the browser gives the request 620 seconds. These limits are
configured allowances. A disconnect or timeout can leave the server running
and some products already committed. The UI shows indeterminate progress,
blocks another submission while waiting, and prompts the user to check the
result after a transport failure.

Large or slow selections can exceed this waiting window and occupy a server
request thread. A future background job could return an ID immediately and
expose persisted status, progress and the final outcome through a separate
endpoint.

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

Codex implemented JDBC batch configuration, category attribute distribution and bulk timeout handling, and verified the changes with regression checks.
