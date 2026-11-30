# Empik Product Catalog

A fullstack Product Information Management (PIM) application for managing an e-commerce catalog.

My main priorities were data consistency, usability and performance when working with large datasets.

## Tech Stack

- **Backend:** Java 21, Spring Boot, Spring Data JPA, Hibernate, Maven
- **Frontend:** React, TypeScript, Material UI, TanStack Query, React Router
- **Database:** MySQL 8.4 LTS, Flyway
- **Infrastructure:** Docker Compose, Nginx
- **Testing:** JUnit, Testcontainers, Node.js test runner

## Getting Started

Docker with Docker Compose v2 is required.

```bash
cp .env.example .env
# Configure credentials in .env
docker compose up -d --build
```

- Application: http://localhost:5173
- Backend health: http://localhost:8080/api/health

## Data Generator

I prepared a synthetic Polish catalog with realistic product names, categories, attributes and valid EAN-13 check digits.

Generate a small dataset:

```bash
curl --max-time 60 -X POST 'http://localhost:8080/api/admin/data/generate?profile=small&products=500&categories=100&attributes=100&dictionaryValues=100&valuesPerProduct=20&seed=20261129&confirm=RESET'
```

Generate the full dataset:

```bash
curl --max-time 600 -X POST 'http://localhost:8080/api/admin/data/generate?profile=full&confirm=RESET'
```

**Note:** Both commands replace existing catalog data.

## Architecture & Design Decisions

- **Architecture:** I chose a layered monolith over microservices to keep deployment simple and business logic centralized.
- **Database:** I considered PostgreSQL but ultimately chose MySQL. The relational model fits the catalog's structured relationships and integrity requirements.
- **Persistence:** I combined JPA for transactional business operations with JDBC batching for efficient data generation.
- **Data consistency:** I enforce required attributes for ACTIVE products during both individual and bulk updates. When a category changes, I remove incompatible attribute values rather than retain obsolete data.
- **Concurrency:** I use optimistic locking to detect conflicting edits and prevent silent overwrites.
- **Frontend:** I use TanStack Query for server state, URL parameters for shareable filters and Material UI for consistent interface components.
- **Bulk updates:** I chose per-product transactions over a single transaction for the entire selection to support partial success and meaningful operation results.

## Testing & Performance

I focused testing on business rules, data integrity, concurrent editing and key user workflows.

- 23 backend tests passed.
- 9 frontend tests passed.
- Lint and production build passed.
- Docker Compose and browser workflows verified.

The full data generation test produced:

| Metric                        |    Result |
| ----------------------------- | --------: |
| Products                      |   200,000 |
| Categories                    |       500 |
| Attribute definitions         |       300 |
| Dictionary values             |    50,129 |
| Product attribute values      | 4,000,000 |
| Generation time               |  215.16 s |
| Detected integrity violations |         0 |

Run the tests:

```bash
(cd backend && ./mvnw test)
(cd frontend && npm ci && node --test tests/*.test.mjs)
```

Detailed benchmarks, test prerequisites and verification procedures are available in [verification notes](docs/verification.md).

## Limitations & Next Steps

Given the assignment's scope, I prioritized data consistency and end-to-end functionality.

With more time, I would focus on:

- Asynchronous bulk processing with progress tracking.
- Query optimization and alternative pagination strategies.
- Multi-value editing for all attribute types.
- Improved conflict resolution and mandatory version validation.

Bulk operations currently run synchronously, and conflict recovery requires manual intervention. Authentication and authorization are outside the assignment scope.

## AI Usage

I used GitHub Copilot and OpenAI Codex to support implementation, debugging, testing and documentation.

AI was particularly useful for scaffolding, troubleshooting persistence issues and generating regression tests. Some implementations required corrections, especially around Hibernate transaction behavior, database constraints and dynamic forms.

I defined the scope, selected technologies, directed corrections and controlled commit approvals. Through manual testing, I identified improvements to the generated catalog, navigation and bulk update workflow.

I treated AI-generated code as an implementation proposal that required verification, rather than a finished solution.
