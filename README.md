# GarageDesk

[![CI](https://github.com/Joaquinkabdot/garagedesk/actions/workflows/ci.yml/badge.svg)](https://github.com/Joaquinkabdot/garagedesk/actions/workflows/ci.yml)

**Appointments, invoicing and stock intake for an independent car repair workshop, with an AI assistant that reads supplier delivery notes (*albaranes*).**

Java 21 · Spring Boot 3.5 · Spring Security (JWT) · JPA/Hibernate · PostgreSQL · Flyway · Angular 18 · Testcontainers · Docker Compose · GitHub Actions · Claude API

---

## The problem

A small workshop (three lifts, a receptionist, a few mechanics) runs on a paper diary, a spreadsheet of parts and an invoicing tool that knows nothing about either. Two things hurt the most:

1. **Booking.** Double-booked lifts and cars promised for a time when every bay is already taken.
2. **Receiving stock.** Every delivery from a parts distributor comes with an *albarán*: 5 to 40 lines of references, descriptions, quantities and prices that somebody re-types into the stock sheet. The distributor's references rarely match the workshop's own codes, so the typing comes with guesswork, and mistakes only show up when the shelf is empty.

GarageDesk covers the loop **book → work → invoice → restock**. Delivery-note intake is AI-assisted: upload a photo, a PDF or the text of an albarán, get a draft matched against your catalogue, fix what the matcher was unsure about, and confirm. Only then does anything touch stock.

> I built a production version of this OCR + LLM delivery-note flow for a real client. GarageDesk is a clean-room, open-source rebuild of the idea in Java/Spring + Angular.

## Screenshots

Captured from the real stack (`docker compose up`, demo data) by the [Screenshots workflow](.github/workflows/screenshots.yml).

| Delivery-note review (offline parser, sample albarán) | Dashboard |
|---|---|
| ![Delivery-note review](docs/screenshots/delivery-note-review.png) | ![Dashboard](docs/screenshots/dashboard.png) |
| **Invoice** | **Weekly schedule** |
| ![Invoice](docs/screenshots/invoice.png) | ![Appointments](docs/screenshots/appointments.png) |

## Features

| Area | What it does |
|---|---|
| **Appointments** | Weekly schedule; bookings are checked against opening hours (Europe/Madrid, DST-safe), 15-minute slots, weekends, **bay capacity** and the same vehicle being booked twice. Concurrent bookings are serialized with a PostgreSQL advisory lock, so the bay limit holds under load (there is a test for it). Jobs move `SCHEDULED → IN_PROGRESS → COMPLETED` (or `CANCELLED`). |
| **Customers & vehicles** | Search by name, phone or plate (`1234 abc`, `1234-ABC` and `1234ABC` are the same plate). |
| **Invoices** | A completed job is invoiced with labour and parts. Parts leave stock in the same transaction. Numbers are **correlative per fiscal year without gaps** (`2026-0001`, `2026-0002`…), as Spanish invoicing rules require: a failed invoice rolls its number back too. VAT is 21 %, applied on the rounded subtotal. |
| **Inventory** | Catalogue with stock, minimum stock, cost, price and margin; low-stock alerts on the dashboard. |
| **Delivery-note intake (AI)** | Upload a photo, PDF or text → extraction → catalogue matching (exact reference, then fuzzy description with a confidence score) → human review → confirm to book stock. Unmatched lines become new catalogue parts priced with a configurable markup. The same supplier note can't be booked twice. |
| **Security** | Stateless JWT (HS256) with three roles, `ADMIN`, `RECEPTION` and `MECHANIC`, enforced per endpoint with `@PreAuthorize` and in the UI with route guards. Login takes the same time whether or not the email exists, so it can't be used to discover accounts. |
| **API** | REST + OpenAPI 3 (Swagger UI at `/swagger-ui.html`); every error is an RFC 9457 *problem detail* with a machine-readable `code`. |

### The AI is optional

| `ANTHROPIC_API_KEY` | Extractor | Reads |
|---|---|---|
| not set (default) | **Rule-based parser**: deterministic, offline | Text albaranes in the usual column layout (`REF  DESCRIPTION  QTY  PRICE  AMOUNT`) or `;`-separated exports, including Spanish number formats (`1.234,50`). It cross-checks each line amount and the taxable base and warns when something doesn't add up. |
| set | **Claude** (`claude-opus-5-5` by default, configurable) through the official Anthropic Java SDK with **structured outputs**: the response is constrained to a JSON schema generated from a Java record, so there is no free-text parsing | Photos (JPEG/PNG/WebP), PDFs and text |

Both implement the same `DeliveryNoteExtractor` port. Tests, CI and the demo run without a key, and nothing in the flow assumes the model is right: a person reviews every draft before stock changes.

## Architecture

```mermaid
flowchart LR
    subgraph Browser
        UI[Angular 18 SPA<br/>standalone components, signals]
    end
    subgraph "Spring Boot 3.5 (Java 21)"
        SEC[Security filter chain<br/>JWT resource server]
        API[REST controllers<br/>OpenAPI · problem details]
        subgraph Domain
            APP[Appointments<br/>SchedulingPolicy]
            INV[Invoices<br/>gapless numbering]
            STK[Inventory]
            DN[Delivery notes<br/>PartMatcher]
        end
        PORT{{DeliveryNoteExtractor}}
        RB[Rule-based parser]
        CL[Claude extractor<br/>structured outputs]
    end
    DB[(PostgreSQL 16<br/>Flyway migrations)]
    ANT[(Anthropic API)]

    UI -- "/api + Bearer JWT" --> SEC --> API --> APP & INV & STK & DN
    DN --> PORT
    PORT -. no API key .-> RB
    PORT -. ANTHROPIC_API_KEY .-> CL --> ANT
    APP & INV & STK & DN --> DB
```

Delivery-note intake, step by step:

```mermaid
sequenceDiagram
    actor R as Receptionist
    participant UI as Angular
    participant S as DeliveryNoteService
    participant X as Extractor (Claude / rule-based)
    participant M as PartMatcher
    participant DB as PostgreSQL
    R->>UI: upload photo / PDF / text
    UI->>S: POST /api/delivery-notes
    S->>X: extract (outside any DB transaction)
    X-->>S: supplier, number, date, lines, warnings
    S->>M: match each line against the catalogue
    S->>DB: save DRAFT (no stock change)
    S-->>UI: draft with match method + confidence
    R->>UI: fix uncertain matches
    UI->>S: PUT /lines/{id}
    R->>UI: confirm
    UI->>S: POST /{id}/confirm
    S->>DB: one transaction: receive stock, create missing parts, CONFIRMED
```

Code layout (package by feature, not by layer):

```
backend/src/main/java/com/garagedesk/
├── auth/           JWT issuing, security config, users and roles
├── customer/       customers and vehicles
├── appointment/    booking rules (SchedulingPolicy), status machine
├── invoice/        totals (InvoiceCalculator), gapless numbering
├── inventory/      parts catalogue and stock
├── deliverynote/   intake workflow, PartMatcher
│   └── extraction/ DeliveryNoteExtractor port + Claude and rule-based adapters
├── dashboard/
└── common/         problem details, money, configuration
frontend/src/app/
├── core/           auth service, interceptor, guards, typed API client
├── shared/
└── features/       dashboard, appointments, customers, invoices, inventory, delivery-notes
```

## Run it

### Everything in Docker (recommended)

```bash
docker compose up --build
```

Open <http://localhost:8081> and log in with `admin@garagedesk.dev` (or `recepcion@…`, `mecanico@…`), password `garagedesk`. Compose starts PostgreSQL, the API (with demo data) and the UI behind nginx. The API is also reachable on <http://localhost:8080/swagger-ui.html>.

To use Claude for photos and PDFs, export a key before starting:

```bash
export ANTHROPIC_API_KEY=sk-ant-...
docker compose up --build
```

### Local development

Requirements: JDK 21, Node 20+, a PostgreSQL 16 (for example `docker compose up db`).

```bash
# API on :8080 with demo data
cd backend
GARAGEDESK_JWT_SECRET=local-dev-only-secret-change-me-0123456789 GARAGEDESK_DEMO_DATA=true ./mvnw spring-boot:run

# UI on :4200, proxying /api to :8080
cd frontend
npm install
npm start
```

### Configuration

| Variable | Default | Meaning |
|---|---|---|
| `GARAGEDESK_DB_URL` / `_USER` / `_PASSWORD` | `jdbc:postgresql://localhost:5432/garagedesk` | Database |
| `GARAGEDESK_JWT_SECRET` | *(required)* | HS256 key, at least 32 bytes; startup fails without it |
| `GARAGEDESK_BAYS` | `3` | Service bays (concurrent jobs) |
| `ANTHROPIC_API_KEY` | *(empty)* | Turns on the Claude extractor |
| `GARAGEDESK_AI_PROVIDER` | `auto` | `auto`, `claude` (fail fast without key) or `rule-based` |
| `GARAGEDESK_AI_MODEL` | `claude-opus-5-5` | Model used for extraction |
| `GARAGEDESK_DEMO_DATA` | `false` | Seed users, customers, parts and appointments |
| `GARAGEDESK_CORS_ORIGINS` | `http://localhost:4200` | Allowed browser origins |

### API example

```bash
TOKEN=$(curl -s localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"recepcion@garagedesk.dev","password":"garagedesk"}' | jq -r .accessToken)

curl -s localhost:8080/api/delivery-notes \
  -H "Authorization: Bearer $TOKEN" \
  -F file=@backend/src/test/resources/samples/albaran-recambios-la-mancha.txt | jq '.lines[] | {description, matchMethod, matchConfidence}'
```

## Tests

```bash
cd backend && ./mvnw verify      # unit + integration (Testcontainers); without Docker the integration tests are skipped locally
cd frontend && npm run test:ci   # Karma + Jasmine in headless Chrome
```

- **Backend unit tests** (no Docker): scheduling rules, including a daylight-saving case; the status machine; invoice arithmetic and rounding; the rule-based albarán parser on a realistic sample and on edge cases; the fuzzy part matcher; the mapping of Claude's structured output.
- **Backend integration tests**: `@SpringBootTest` + MockMvc against a real PostgreSQL 16 started by **Testcontainers**, with the clock pinned. They cover auth and roles, problem details, eight concurrent bookings competing for three bays, six concurrent invoices that must get consecutive numbers, an invoice that fails on stock and must not burn a number, and the whole delivery-note flow from upload to stock.
- **Frontend**: auth service, JWT interceptor (401 → logout, other errors kept), route guards, error messages, the invoice-total preview (same rounding rules as the server) and the delivery-note review component.

Results from the green CI run [46109512883](https://github.com/Joaquinkabdot/garagedesk/actions/runs/46109512883) (GitHub-hosted Ubuntu runner): **63 backend tests** (41 unit + 22 integration) and **19 frontend tests**, 0 failures. Locally (Windows 11), the 41 backend unit tests and the 19 frontend tests pass. The integration tests were not run locally because Docker could not start on that machine, so CI is where they are verified.

## Technical decisions

- **Gapless invoice numbers without a sequence.** PostgreSQL sequences leak values on rollback, which is not allowed for Spanish invoices. A per-year counter row is incremented with `INSERT … ON CONFLICT DO UPDATE … RETURNING` inside the invoice transaction. The row lock serializes issuers and a rollback restores the counter. The cost is that invoice issuing is serialized per year, which is irrelevant at workshop scale.
- **Bay capacity under concurrency.** "Count the overlapping jobs, then insert" is a race. Bookings take a transaction-scoped `pg_advisory_xact_lock` keyed by the day, so concurrent bookings for different days never block each other.
- **The LLM call never holds a DB connection.** Extraction can take seconds, so it runs before the short write transaction that saves the draft.
- **Structured outputs instead of prompt-and-parse.** The Claude response is constrained to the schema of a Java record; the domain then validates it again (quantities > 0, dates, blanks). Refusals and truncated output are mapped to explicit errors.
- **Human in the loop by design.** Exact-reference matches get confidence 1.0; fuzzy name matches are capped at 0.95 and flagged, so a reviewer always sees them. Nothing reaches stock until someone confirms.
- **Rule-based parser as a first-class adapter**, not a mock: it makes the product usable offline and keeps CI deterministic and free.
- **Package by feature, DTOs as records, no Lombok, `open-in-view` off.** Views are built inside service transactions, so there are no lazy-loading surprises in controllers.
- **Problem details everywhere** with stable `code`s (`no-bay-available`, `insufficient-stock`, `duplicate-delivery-note`…) that the UI can show as they are.
- **Money is `BigDecimal` / `NUMERIC`** end to end. The frontend preview works in integer cents.

## What I'd do next

- Store the uploaded file (S3/MinIO) next to the draft and show it side by side during review.
- An extraction eval set (photos of real albaranes with ground truth) to compare models and prompts on field-level accuracy.
- Verifactu-compliant invoice records and PDF rendering.
- Reorder suggestions from minimum stock and supplier history.
- Refresh tokens and per-user audit log.

## License

MIT
