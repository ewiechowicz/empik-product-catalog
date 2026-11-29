# Incremental implementation plan

This plan prioritizes a working, maintainable end-to-end application and preservation of the ACTIVE-product invariant. Items marked **Proposal** are architectural options, not finalized decisions. The assignment is time-bounded, so some data-volume and UX requirements may require a focused implementation or documented simplification.

## Final requirements audit

Audited against `ef1147d` and the observed MySQL, Docker Compose and browser runs.
**Verified** means fully implemented and verified. **Limited** means implemented
with limitations. **Missing** means not implemented or not delivered.

| Requirement | Status | Implementation and evidence |
| --- | --- | --- |
| §1 Employee PIM | Verified | Compose demo covers the catalog workflows. |
| §2 Category tree and inherited definitions | Verified | Adjacency list with ancestor traversal and inherited API attributes. Tests cover nested categories and generated depth six. |
| §2 Unique attribute code, name, four types, required and cardinality flags | Verified | Flyway constraints and JPA model. MySQL and domain tests exercise the model. |
| §2 Dictionary with many allowed values | Verified | 50,000 values in one generated dictionary and paginated search measured. |
| §2 Product identity, name, category, values, status and modification date | Verified | Domain and listing use these fields. Unique EAN enforced by MySQL and checked through HTTP. |
| §3 ACTIVE requires all applicable required values, including inherited ones | Verified | Service enforces on creation and edits. Invalid ACTIVE changes roll back. MySQL checks found zero violations after bulk updates. |
| §4 List columns and calculated completeness | Verified | List API and table expose name, EAN, full path, status, required-value fraction and modification date. |
| §4 Partial name/EAN, descendant category, status and dictionary-value filters | Verified | HTTP scenarios and full dataset measurements. |
| §4 Sorting, pagination and shareable URL | Verified | HTTP checks covered name sorting, both directions of modified-date sorting and pagination. Browser checks covered URL restoration. |
| §5 Inherited dynamic forms and four controls | Verified | Effective attributes load by category. Forms render text, number, checkbox and dictionary autocomplete. |
| §5 Single and multiple values | Limited | Backend models both. Only the dictionary form has a multi-value editor. |
| §5 Dictionary selection, inline creation and duplicate prevention | Verified | Browser inline creation and MySQL case/accent-insensitive uniqueness, including concurrent inserts. |
| §5 Required/type validation and category changes | Verified | Backend validation and category-change regression. README describes removal of inapplicable values. |
| §5 Concurrent editing | Limited | Versioned UI edits and attribute-only changes return 409 for stale writes. Manual refresh/reapply. API version remains optional. |
| §6 Individual selection and set a value | Limited | Both selection modes work. UI sets one dictionary value per operation. API accepts other typed payloads. |
| §6 All matches at large scale | Limited | Selection uses the same filters. 2,780 matches measured through direct API; tens of thousands and prolonged proxy requests remain unverified. |
| §6 ACTIVE invariant and outcome | Verified | Per-product transactions preserve validation. Response provides counts and failed IDs, and UI displays counts and transport uncertainty. |
| §7 Target counts, depth and average | Verified | MySQL confirmed 200,000 products, 500 categories, depth six, 300 definitions, 50,000 dictionary values and 4 million product values, exactly 20 per product. |
| §7 Realistic distribution and performance | Limited | Synthetic distributions and limited type/cardinality diversity. Revised attribute coverage verified by simulation and isolated SQL, with no revised full run. Offset pagination, hierarchy filters and synchronous bulk have measured costs. |
| §8 Java, React/TypeScript, MySQL, documented stack | Verified | Compose and dependency manifests match the stack. Node.js test runner is the actual frontend runner. |
| §8 Authentication and authorization | Missing | Explicitly out of scope. |
| §9 Private link or archive with Git history | Missing | Local repository and history are ready. No submission link or archive has been prepared. |
| §9 Incremental history, Compose startup, tests and documentation | Verified | Conventional history, clean-tree Compose configuration, current test results, documented trade-offs, omissions, improvements and AI use. |
| §10 Evaluation conditions | Limited | Scope is documented. Actual candidate preparation and understanding are outside automated verification. |

### Architecture proposals (§11)

| Proposal | Status | Actual implementation |
| --- | --- | --- |
| API-first/domain organization | Verified | REST API and domain, repository, service and API packages within one application. |
| Transactional, optimized bulk writes | Limited | Invariant-checked transactions per product. Synchronous execution limits scale. |
| Flyway and repeatable demo generation | Verified | Flyway seed and explicit seeded generator. Interrupted generation can leave partial data. |
| Indexed queries and pagination | Limited | MySQL indexes and offset pagination. Keyset pagination is a future option. |
| Optimistic locking | Verified | Versioned concurrent edits exercised with HTTP 409 and JPA regression tests. |
| Router URL state, TanStack Query and Docker Compose | Verified | Present in the implementation, with refresh and Compose smoke checks. |

### Final verification and open work

- Backend 22/22 and frontend 5/5 passed. Frontend lint and build passed.
- Compose, MySQL, Flyway, API and selected browser workflows were verified. The audit smoke check was read-only and retained 200,000 products.
- README records measured timings and their dataset/configuration scope.
- Submission packaging or private repository sharing remains pending. Product
  follow-ups include asynchronous bulk jobs, richer edit-conflict UX,
  non-dictionary multi-value controls and further performance verification.

## Historical milestone notes

The sections below retain the original planning and earlier verification snapshots. The final audit above supersedes their pending statuses.

## Final implementation status — 2026-11-29

Existing implementation commits:

- `78a09de` — chore: bootstrap fullstack application
- `b4b6a09` — feat: implement core product backend
- `2c62b70` — feat: implement product catalog frontend
- `51f0c70` — docs: finalize project documentation
- `dbac9ec` — feat: implement bulk attribute updates
- `68b9906` — feat: implement large-scale data generator
- `5cdbb70` — feat: implement searchable dictionary autocomplete

Completed in the dictionary milestone:

- Server-side search and paginated results with a 300 ms client debounce.
- Single and multiple selections in product forms, inline creation, and previously saved labels.
- Searchable filter and bulk controls, with the filter persisted in the URL.
- MySQL uniqueness and HTTP 409 for duplicate creates, including concurrent requests.
- Frontend production build, lint, four focused frontend API tests, and six backend unit tests passed.

Remaining verification and requirements:

- Run the compiled MySQL dictionary integration tests once Docker responds. Complete the Docker Compose smoke test and browser end-to-end tests.
- Full concurrent product-edit UX, including a guided refresh and retry flow.
- Full-scale generator run, representative performance measurements, and bulk concurrency verification.

## Runtime verification — 2026-11-29

- Preserved the existing history and the five pre-existing formatting edits.
- Confirmed Docker CLI 28.1.1, Compose 2.35.1, and valid Compose syntax on Intel macOS 12.7.6.
- The daemon socket timed out. Docker host logs show a full disk, and VM logs show I/O errors and an EXT4 read-only remount. Host free space at inspection was 2.2 GiB.
- Unit tests: backend 9/9 and frontend API 4/4. Frontend lint and production build passed. The integration run was interrupted during Testcontainers initialization after 50 seconds.
- Corrected generator selection and category construction. Unit tests verify an average of 20 values where at least 20 are applicable, required values for ACTIVE products, and a six-level full profile. Dictionary IDs are sampled from the values actually generated. SQL execution and throughput still require MySQL.
- No generator reset was executed. README documents the isolated Compose setup, both generation commands and SQL verification.
- After Docker Desktop recovers, verify running containers, health and Flyway, then verify category inheritance, listing and filters, product writes and conflicts, dictionary creation, both bulk modes and real generator row counts.

## Actual progress — Milestone 0 bootstrap

Completed on 2026-11-29:

- Docker Desktop, Docker Engine 28.1.1 and Docker Compose 2.35.1 verified.
- MySQL 8.4.13 started from `mysql:8.4`, with named volume and health check.
- Backend, Flyway migration and `/api/health` endpoint added and verified.
- React/TypeScript/Vite frontend added with Material UI, TanStack Query and React Router.
- Dockerfiles and complete Docker Compose services added.
- Backend Testcontainers tests and frontend build/lint verified.
- No domain functionality or Git commits were created.

## Milestone 0 — Verified project skeleton

**Core**

1. Verify Java 21, Maven, Node.js, Docker and Docker Compose locally; do not upgrade or install them as part of the skeleton setup.
2. Create a minimal monorepo structure for backend and frontend.
3. Configure Spring Boot, MySQL and Flyway; run Flyway migrations.
4. Configure React, TypeScript and Vite.
5. Add Docker Compose and document the single-command startup approach.
6. Add smoke tests and verify the complete skeleton starts locally.
7. Create and verify the initial application skeleton commit only after explicit approval.

**Compatibility focus**

- macOS Monterey 12.7.6 is installed on Intel x86_64.
- Prefer Docker images with `linux/amd64` compatibility or verify a native ARM/AMD64 mismatch is absent.
- Test Java 21 availability under this operating system before building backend dependencies.
- Keep Maven and npm commands explicit and avoid global environment assumptions.
- Pin tool and image versions where compatibility or reproducibility requires it.

## Milestone 1 — Core domain and database model

**Core**

1. Model categories, attributes, category-attribute inheritance, dictionaries and products.
2. Add `TEXT`, `NUMBER`, `BOOLEAN` and `DICTIONARY` attribute handling.
3. Represent required and single- or multi-valued attributes explicitly.
4. Use MySQL constraints and indexes for EAN uniqueness and common filters.
5. Implement full category-path retrieval.
6. Implement optimistic locking for products.
7. Add backend unit/integration tests for model and persistence behavior.

**Proposal**

- Store category attribute inheritance through category-level associations instead of copying inherited definitions into every category.
- Store typed attribute values in a normalized table with database constraints for value shape and indexable lookup columns.
- Use a single current-version product record with optimistic locking; alternative event/versioned histories are out of scope.

**Technical risks**

- Arbitrary-depth category queries must avoid recursive per-node queries.
- Multi-valued and dictionary values create join and cardinality costs.
- The lack of native Java 21 or Docker currently on this workstation could block verification until infrastructure is made available with user approval.

## Milestone 2 — Active invariant and product API

**Core**

1. Define a single backend service as the invariant boundary for create, update and status changes.
2. Calculate applicable attributes, including inherited attributes, for a product category.
3. Reject activation when a required attribute is missing or invalid.
4. Prevent an `ACTIVE` product from retaining missing required attributes after editing.
5. Validate text, number, boolean, dictionary and multi-value rules on the backend.
6. Prevent duplicate dictionary values and expose dictionary creation.
7. Implement create/edit/category-change endpoints with validation errors.

**Category-change proposal**

- Preserve values whose attributes remain applicable and detach or retain only metadata for values that are no longer applicable.
- The final behavior will be documented in `README.md` and tested; a final decision is not made at planning time.

**Alternative considered**

- Reject category changes with incompatible values: safest for data integrity but less convenient.
- Automatically remove obsolete values: convenient but potentially destructive.
- Retain obsolete values as inactive metadata: preserves auditability but adds product complexity.

**Tests**

- Unit tests for applicability and completeness calculations.
- Integration tests for activation, edits and category changes.
- Test an active product under concurrent updates where the final database state remains valid.

## Milestone 3 — Product listing

**Core**

1. Implement server-side pagination and sorting.
2. Implement partial name/EAN search.
3. Implement category filtering with descendant categories.
4. Implement status filtering.
5. Implement filtering by dictionary attribute value.
6. Return complete category paths and completeness totals.
7. Add database indexes for the main filters and bounded sort paths.

**Core frontend**

1. Build a shareable URL-backed list view with React Router search parameters.
2. Preserve filters, sorting and page across refreshes.
3. Use TanStack Query for server state and loading/error handling.
4. Use Material UI for controls and table presentation.

**Proposal**

- Offset pagination for the first implementation is acceptable for a bounded assignment, with keyset pagination considered if the generated dataset reveals large-page instability or cost issues.

**Tests**

- Backend query/filter integration tests.
- Frontend URL-state tests or Vitest component tests for refresh/share behavior.
- A small realistic dataset test for descendant filtering and dictionary joins.

## Milestone 4 — Dynamic product forms

**Core**

1. Return dynamic attribute definitions for a category, including inherited attributes.
2. Render controls according to attribute type and cardinality.
3. Validate required fields and supported values in the UI and backend.
4. Support inline creation of missing dictionary values.
5. Handle category changes and display which values remain applicable.
6. Display optimistic-lock conflicts clearly and offer refresh/retry workflows.

**Concurrent editing proposal**

- Use a product version field and reject stale `PUT`/`PATCH` requests with HTTP 409 Conflict.
- The UI reloads the latest product and asks the user to reapply changes.

**Tests**

- Frontend tests for type-specific controls and validation.
- Backend tests for stale writes and category-change behavior.

## Milestone 5 — Bulk updates

**Core**

1. Support explicit individual product selection.
2. Support `select all matching current filters` without loading every product into the browser.
3. Set one selected attribute across the selection.
4. Execute updates transactionally or in bounded batches.
5. Revalidate every resulting `ACTIVE` product invariant.
6. Return counts of updated, unchanged and rejected products or a clear failure summary.

**Proposal**

- Use server-side filter criteria for select-all rather than sending tens of thousands of IDs.
- Process in bounded transactions/batches to reduce lock duration and memory use.
- Reject any operation that would make an active product incomplete; alternative partial-success behavior must be explicitly reported.

**Technical risks**

- Large selections can create oversized SQL lists, long locks and transaction rollback costs.
- Concurrent edits require version or revalidation handling.
- The bulk operation may need to stop before a partial update rather than silently accept partial success.

**Tests**

- Individual selection, filter-based select-all and invariant-preserving update tests.
- Concurrency test for a product changed after bulk-operation validation.

## Milestone 6 — Production-like data generator

**Core**

1. Generate approximately 500 categories with up to 6 hierarchy levels.
2. Generate approximately 300 attributes.
3. Generate a 50,000-value dictionary.
4. Generate 200,000 products with realistic status, category and attribute distributions.
5. Generate an average of 20 attribute values per product.
6. Support bounded commands for reset and seed operations.
7. Measure representative query latency and optimize the highest-cost plans.

**Potential enhancement**

- A staging/CLI mode for seed generation is preferred over running expensive generation automatically during ordinary startup.

**Tests**

- Structural data-volume tests or SQL assertions for counts and hierarchy depth.
- Smoke test representative listing/search/filter queries.
- Verify the bulk-update path is correct on a generated subset rather than timing every operation.

## Milestone 7 — Delivery hardening

**Core**

1. Provide `docker compose up` instructions and a complete documented startup.
2. Run backend unit/integration tests and frontend tests.
3. Document architecture, alternatives, simplifications, omissions and future improvements in `README.md`.
4. Document actual AI use, where it helped and where corrections were necessary.
5. Clean temporary files and preserve a meaningful Git history.
6. Prepare the private repository or archive deliverable without rewriting existing history.

## Potential enhancements (not required for the focused core)

- Full audit history for product changes.
- Fine-grained authentication and authorization.
- Import/export for CSV or spreadsheet formats.
- Workflow approvals and category-management administration.
- Keyset pagination and read-optimized projections.
- Full-text search and external search infrastructure.
- Change events, outbox or asynchronous bulk-operation status tracking.
- Data warehouse/reporting exports.

## Scope omission decisions

At the start of implementation, authentication and authorization remain out of scope. The exact omission scope for category administration, advanced concurrency UX and bulk-operation administration should remain explicit in `README.md` rather than silently disappearing.

## Cross-cutting priorities

- Backend validation is mandatory for every business invariant.
- Database constraints and transactions protect correctness beyond application validation.
- Efficient indexes and bounded queries take precedence over speculative optimization.
- Relevant tests take precedence over implementing every optional enhancement.
- The final implementation may document a smaller, tested subset if the 4–6 hour constraint prevents all features.
