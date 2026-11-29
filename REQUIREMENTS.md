# Recruitment project requirements

## 1. Business context

Build a Product Information Management (PIM) application for employees maintaining an e-commerce product catalog.

## 2. Data model

- Categories form a tree of arbitrary depth.
- Categories define attributes inherited by all descendant categories.
- Every attribute has:
  - a unique code;
  - a name;
  - a type: `TEXT`, `NUMBER`, `BOOLEAN` or `DICTIONARY`;
  - a required flag;
  - a single-valued or multi-valued flag.
- Dictionaries contain allowed values and may contain tens of thousands of entries.
- Every product has:
  - a unique EAN;
  - a name;
  - exactly one category;
  - attribute values;
  - status `DRAFT` or `ACTIVE`; and
  - a last modification date.

## 3. Critical business invariant

- A product may become `ACTIVE` only when every required attribute applicable to its category, including inherited attributes, is populated.
- An `ACTIVE` product must never have missing required attributes.
- The invariant must be preserved after individual edits and bulk updates.
- Validation of this invariant must be performed on the backend and must not rely only on frontend behavior.

## 4. Product listing

The listing must display:

- product name;
- EAN;
- full category path;
- status;
- completeness in the form `populated required attributes / total required attributes`; and
- last modification date.

It must support:

- partial-name and partial-EAN search;
- category filtering, including products in descendant categories;
- status filtering;
- filtering by a selected dictionary attribute value;
- sorting by name and modification date;
- pagination; and
- persistence of filters, sorting and current page across browser refreshes.

The list URL must represent the current view and be shareable.

## 5. Product creation and editing

- Dynamic forms must be generated from the attributes applicable to the selected category, including inherited attributes.
- The UI must use suitable controls for text, number, boolean and dictionary attributes.
- Single-valued and multi-valued attributes must be supported.
- Dictionary values must be selectable from a list.
- Users must be able to create missing dictionary values directly from the product form.
- Duplicate values within a dictionary must be prevented.
- Required fields and attribute value types must be validated.
- Users must be able to change a product category.
- The decision for attribute values that become inapplicable after a category change must be documented in `README.md`.
- Concurrent editing of the same product by multiple users must be handled.

## 6. Bulk updates

- Users must be able to select individual products.
- Users must be able to select all products matching the current filters, potentially tens of thousands.
- Users must be able to set the value of a selected attribute on the selected products.
- A bulk update must preserve the `ACTIVE` product invariant.
- The operation outcome must be reported to the user.

## 7. Production-like data volume

A data generator must support realistic data of this scale:

- 200,000 products;
- approximately 500 categories;
- up to 6 category hierarchy levels;
- approximately 300 attribute definitions;
- a dictionary with 50,000 values; and
- an average of 20 attribute values per product.

Generated data must have a realistic distribution, and the application must perform efficiently at this scale.

## 8. Technology constraints

- Backend: Java or Kotlin.
- Frontend: React with TypeScript.
- Additional technologies may be selected.
- Authentication and authorization are out of scope.
- The selected stack uses MySQL; PostgreSQL is not permitted.
- The selected project technologies are documented in `AGENTS.md`.

## 9. Deliverables

- Git repository, provided as a private repository link or archive containing the `.git` directory.
- Meaningful Git commit history without flattening.
- Instructions for running the complete application, preferably via `docker compose up`.
- Relevant automated tests.
- `README.md` describing:
  - architectural decisions;
  - considered alternatives;
  - simplifications and omissions;
  - potential future improvements; and
  - actual AI usage, including where AI helped and where corrections were necessary.

## 10. Evaluation constraints

- The employer estimates 4–6 hours and does not expect every requirement to be implemented.
- Prefer a smaller, well-implemented solution over a larger, poorly implemented one.
- AI-assisted development is permitted, but the candidate must understand and explain all submitted code.

## 11. Architectural proposals (not final decisions)

The following proposals are planning suggestions and require validation during implementation:

- API-first backend modularized around product, category, attribute and dictionary domains.
- A transactional, optimized bulk-update command with backend invariant checks.
- Flyway migrations and repeatable seed/demo data generation.
- Indexed MySQL queries and pagination with keyset pagination considered for some large-result operations.
- Optimistic locking for concurrent product edits.
- URL-backed list state implemented with React Router search parameters.
- TanStack Query for server state and caching.
- Docker Compose for MySQL, backend and frontend.
