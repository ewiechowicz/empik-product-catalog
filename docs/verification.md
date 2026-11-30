# Project Verification

See the [README](../README.md) for default Compose startup and test commands.

## Isolated catalog verification

The generator resets its target catalog. Run these commands only with approval
to reset the disposable catalog. The override uses a separate Compose project
and MySQL volume. The isolated API uses port 18080 and the browser UI is
at http://127.0.0.1:15173.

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
  frontend:
    container_name: !reset null
    ports: !override ["127.0.0.1:15173:80"]
YAML

docker compose -p "$generator_project" -f compose.yaml -f "$generator_override" config --quiet
docker compose -p "$generator_project" -f compose.yaml -f "$generator_override" up -d --build --wait --wait-timeout 120
```

Quick preview with 500 products, 100 categories, 100 definitions and
100 synthetic model codes, plus the small curated dictionaries:

```bash
curl --max-time 60 -sS --fail-with-body -X POST 'http://127.0.0.1:18080/api/admin/data/generate?profile=small&products=500&categories=100&attributes=100&dictionaryValues=100&valuesPerProduct=20&seed=20261129&confirm=RESET'
```

The full profile creates 200,000 products, 500 categories at depth six,
300 definitions, 50,000 device models in one dictionary plus the curated
dictionaries, and approximately 4,000,000 product attribute rows. It
replaces the preview catalog on the same isolated volume:

```bash
curl --max-time 600 -sS --fail-with-body -X POST 'http://127.0.0.1:18080/api/admin/data/generate?profile=full&seed=20261129&confirm=RESET'
```

Run these read-only checks after either profile. The required-attribute check
uses an indexed temporary table scoped to the MySQL session.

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
CREATE TEMPORARY TABLE required_attributes (
    category_id BIGINT NOT NULL,
    attribute_id BIGINT NOT NULL,
    PRIMARY KEY (category_id, attribute_id)
);
INSERT INTO required_attributes
WITH RECURSIVE ancestry AS (
    SELECT id AS leaf, id AS ancestor, parent_id FROM categories
    UNION ALL
    SELECT a.leaf, c.id, c.parent_id FROM ancestry a JOIN categories c ON c.id = a.parent_id
)
SELECT DISTINCT a.leaf, ca.attribute_id
FROM ancestry a JOIN category_attributes ca ON ca.category_id = a.ancestor
JOIN attribute_definitions d ON d.id = ca.attribute_id AND d.required_flag = 1;
SELECT COUNT(DISTINCT p.id) AS active_missing_required
FROM required_attributes r
STRAIGHT_JOIN products p FORCE INDEX (idx_products_category_status)
    ON p.category_id = r.category_id AND p.status = 'ACTIVE'
LEFT JOIN product_attribute_values v FORCE INDEX (idx_pav_product_attribute)
    ON v.product_id = p.id AND v.attribute_id = r.attribute_id
WHERE v.id IS NULL;
SQL
```

## Performance measurements

Measured on Intel macOS Monterey 12.7.6, Docker Desktop 4.41.2 and Compose
2.35.1. Docker had 8 vCPUs and 7.75 GiB RAM during the historical full run.

| Dataset | Products | Product attribute values | Generation time |
| --- | ---: | ---: | ---: |
| Polish preview | 500 | 9,254 | 0.961 s |
| Polish full | 200,000 | 4,000,000 | 215.161 s |
| Historical small | 100 | 2,000 | 6.49 s |
| Historical full | 200,000 | 4,000,000 | 259.90 s |
| Historical JDBC batch check | 500 | 10,000 | 1.344 s |

The Polish preview included 100 categories, 100 definitions and 229 dictionary
entries. The Polish full run included 500 categories at depth six and 50,129
dictionary entries, including 50,000 models. SQL confirmed exactly 20 values
per product and use of all 300 definitions. It found zero duplicate or invalid
EANs, duplicate dictionary entries, invalid category or attribute
references, type or cardinality violations, or ACTIVE products missing
required values.

The historical full run included 500 categories at depth six, 300 definitions
and 50,000 dictionary entries. A temporary JDBC URL override enabled batch
rewriting for that run, and the historical distribution used 49 definitions.
SQL integrity checks passed before and after bulk updates. The separate
historical batch check used 50 categories, all 100 definitions, 1,000
dictionary entries and 21 INSERT statements. Its SQL integrity checks
also passed.

| Direct API operation on the historical full dataset | Median of three sequential requests |
| --- | ---: |
| First 20-row page | 426 ms |
| Last page | 1,146 ms |
| Name search | 744 ms |
| EAN search | 543 ms |
| Name search with category and status filters | 2,658 ms |
| Dictionary-value filter | 288 ms |
| Dictionary autocomplete | 54 ms |

One historical filtered bulk update of 2,780 ACTIVE products took 224.41 s
with zero failures or skips. The allocated Docker disk image grew from
4.01 to 5.78 GiB during verification. The API and bulk figures are a baseline
for the earlier dataset. The Polish catalog measurements cover generation.

## Environment notes

The isolated Compose configuration requires support for `!reset` and
`!override`. Default host ports are 3306, 8080 and 5173. Set `MYSQL_PORT`
in `.env` to resolve a host MySQL port conflict. The backend still connects
to port 3306 inside the Compose network. Fixed container names permit one
default stack per Docker engine.

If Testcontainers cannot discover Docker Desktop's per-user socket on macOS:

```bash
(cd backend && DOCKER_HOST="unix://$HOME/.docker/run/docker.sock" \
  TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock ./mvnw test)
```
