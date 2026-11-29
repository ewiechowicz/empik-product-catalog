# Empik Product Catalog

Product Information Management (PIM) application for employees maintaining an
e-commerce catalog. It provides product lists, dynamic category-specific
forms, dictionaries and bulk updates.

The backend uses Java 21, Spring Boot, Maven, Spring Data JPA and Hibernate.
MySQL 8.4 LTS stores the catalog and Flyway manages schema and sample data.
The frontend uses React, TypeScript, Vite, Material UI, React Router and
TanStack Query. Docker Compose runs MySQL, the API and an Nginx frontend.
Backend tests use JUnit and MySQL Testcontainers. Frontend API tests use the
Node.js test runner.

## Prerequisites

- Docker Engine or Docker Desktop with the Docker Compose v2 plugin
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
docker compose up -d --build
```

Applications:

- Frontend: http://127.0.0.1:5173
- Backend health: http://127.0.0.1:8080/api/health
- Frontend proxy health: http://127.0.0.1:5173/api/health
- MySQL: `127.0.0.1:3306`

Docker publishes ports only on localhost. Ports 3306, 8080 and 5173 must
be available for the default URLs. Set `MYSQL_PORT` in `.env` if the host
already uses 3306. The backend connects to MySQL over the Compose network,
so the host port override does not change its JDBC URL. Fixed container
names require one default stack per Docker engine. The isolated generator
example below requires a Compose version with `!reset` and `!override`
support. Initial builds need access to Docker Hub, Maven Central and the npm
registry. Java and Node.js are installed inside the build images.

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
npm ci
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

## Verification

- Backend: 22 tests passed with MySQL 8.4 Testcontainers.
- Frontend: five API tests passed. Lint and the production build passed. Vite reports a bundle-size advisory.
- Compose: MySQL health, Flyway migrations, API and frontend proxy were verified. Browser checks covered URL state restoration, inline dictionary creation and bulk loading, duplicate-submit prevention and error recovery. HTTP checks covered product creation and editing, unique EAN, inherited attributes, ACTIVE validation, filtering, both bulk selection modes and stale-version conflicts.
- Full-scale measurements and the isolated generator verification appear below. See [the requirements audit](PLAN.md#final-requirements-audit) for coverage and open items.

The runtime checks were performed on Intel macOS Monterey 12.7.6 with Docker
Desktop 4.41.2 and Compose 2.35.1. The local Docker VM recovered from an
earlier disk-space incident before the successful checks. If Testcontainers
cannot discover Docker Desktop's per-user socket on macOS, use this local
override from the backend directory:

```bash
DOCKER_HOST="unix://$HOME/.docker/run/docker.sock" \
TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock ./mvnw test
```

## Data generator verification

The generator resets its target catalog. Run these commands only with approval
to reset the disposable catalog. The override uses a separate Compose project
and MySQL volume, and exposes only its backend on port 18080.

```bash
generator_project="empik-generator-$(date +%Y%m%d%H%M%S)"
generator_override="$(mktemp /tmp/empik-generator.XXXXXX)"
cat > "$generator_override" <<'YAML'
services:
  mysql:
    container_name: !reset null
    ports: !reset []
  backend:
    container_name: !reset null
    ports: !override ["127.0.0.1:18080:8080"]
YAML

docker compose -p "$generator_project" -f compose.yaml -f "$generator_override" config --quiet
docker compose -p "$generator_project" -f compose.yaml -f "$generator_override" up -d --build --wait --wait-timeout 120 backend
```

Small profile, expected 100 products, 20 categories, 30 attributes, 100
dictionary values, 2,000 product attribute rows, and a maximum depth of 3:

```bash
curl -sS --fail-with-body -X POST 'http://127.0.0.1:18080/api/admin/data/generate?profile=small&products=100&categories=20&attributes=30&dictionaryValues=100&valuesPerProduct=20&seed=20261129&confirm=RESET'
```

Full profile, expected 200,000 products, 500 categories, 300 attributes,
50,000 dictionary values, 4,000,000 product attribute rows, and a maximum depth
of 6. This resets the small catalog in the same disposable instance:

```bash
curl -sS --fail-with-body -X POST 'http://127.0.0.1:18080/api/admin/data/generate?profile=full&seed=20261129&confirm=RESET'
```

Run after either profile. The expected actual average is 20, with zero
dictionary duplicates and zero ACTIVE products without the required value.

```bash
docker compose -p "$generator_project" -f compose.yaml -f "$generator_override" exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -h 127.0.0.1 -u "$MYSQL_USER" "$MYSQL_DATABASE"' <<'SQL'
SELECT (SELECT COUNT(*) FROM categories) AS categories,
       (SELECT COUNT(*) FROM attribute_definitions) AS attributes,
       (SELECT COUNT(*) FROM products) AS products,
       (SELECT COUNT(*) FROM product_attribute_values) AS product_attribute_values,
       (SELECT COUNT(*) FROM product_attribute_values) /
       NULLIF((SELECT COUNT(*) FROM products), 0) AS average_values_per_product;
WITH RECURSIVE tree AS (
    SELECT id, 1 AS depth FROM categories WHERE parent_id IS NULL
    UNION ALL
    SELECT c.id, tree.depth + 1 FROM categories c JOIN tree ON c.parent_id = tree.id
)
SELECT COUNT(*) AS reachable_categories, MAX(depth) AS max_depth FROM tree;
SELECT dictionary_id, COUNT(*) AS dictionary_values,
       COUNT(*) - COUNT(DISTINCT value) AS duplicates
FROM dictionary_values GROUP BY dictionary_id;
SELECT COUNT(*) AS active_missing_required
FROM products p
WHERE p.status = 'ACTIVE' AND NOT EXISTS (
    SELECT 1 FROM product_attribute_values v
    JOIN attribute_definitions a ON a.id = v.attribute_id
    WHERE v.product_id = p.id AND a.code = 'attr_000'
);
SQL
```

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

## Architecture and database design

The browser uses a same-origin REST API through Nginx. Spring MVC controllers
delegate product writes and bulk operations to services that manage the
transaction boundaries. Spring Data JPA handles domain persistence. JDBC
batches seed synthetic data. This is one backend deployment.

Flyway creates a self-referencing category tree, a category-to-attribute
association, products with one category, dictionary values scoped to their
dictionary, and typed product attribute rows. Foreign keys protect
references, unique constraints protect EAN and dictionary values, and a
check constraint requires exactly one typed column per attribute row.
Backend validation checks applicability, dictionary ownership, cardinality
and required values. An ACTIVE product must contain every required
attribute inherited from its category and ancestors. The same validation
runs for individual edits and bulk updates.

## Architectural decisions and trade-offs

- Offset pagination is used for the initial implementation; keyset pagination can replace it for very large datasets.
- Dictionary search uses 20-value server pages and a 300 ms debounce. Results use stable ordering by value and ID, with an explicit load-more option that also works from the keyboard. Substring search can scan the selected dictionary, so benchmark it on the generated dataset before choosing a different index or search strategy.
- Dictionary creation strips surrounding whitespace and uses the MySQL unique key on dictionary ID and value with a case- and accent-insensitive collation. The database resolves concurrent inserts atomically and duplicate creation returns HTTP 409. The search cache is invalidated after the attempt so the existing value can be selected.
- Category inheritance is resolved dynamically along the parent chain.
- Category changes remove obsolete attribute values to preserve the ACTIVE invariant without stale values.
- Product edits flush attribute deletions before inserting replacements so retained values can reuse their unique keys. Both operations run in one transaction and roll back together if validation fails. This keeps full replacement semantics with an extra flush for products that already have values.
- Typed values use type-specific columns and backend validation.
- Optimistic locking uses JPA `@Version`, including attribute-only edits. The UI sends the loaded version and shows HTTP 409 conflicts. Refreshing and reapplying changes is manual. Clients that omit the optional version do not get stale-form detection.
- Bulk updates materialize the matching IDs before writing and commit per product, so the response can count successes, skips and failures. The UI sets one dictionary value. The API also accepts text, number and boolean payloads. Multi-value bulk editing and atomic rollback for the entire selection are outside this scope.
- The form supports multiple dictionary selections. Text, number and boolean controls edit one value each, although the backend model can accept multiple values for definitions that allow them.
- Authentication and authorization are out of scope. The generator is a local development endpoint. It resets the selected catalog and commits in batches, so an interrupted run can leave partial data.

## AI usage

GitHub Copilot generated the initial dictionary autocomplete component and
parts of its form integration. OpenAI Codex assisted with implementation,
debugging and verification across the project. AI-assisted code included
scaffolding, Flyway migrations, backend domain and REST code, React UI
changes and regression tests. Corrections during development included MySQL
key sizing, JPA entity loading and write ordering, and TypeScript/MUI types.

Codex completed the Material UI integration, corrected form state to preserve dictionary cardinality and labels, added server-side conflict handling and added focused verification.

Codex diagnosed the Hibernate write order, corrected the replacement transaction, and added MySQL regression coverage for dictionary edits and rollback.

Codex implemented JDBC batch configuration, category attribute distribution and bulk timeout handling, and verified the changes with regression checks.
