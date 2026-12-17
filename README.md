# WarrantyVault

**WarrantyVault** is an AI-powered receipt, warranty, and preventive maintenance tracker built with **Java 21**, **Spring Boot 4.1.3**, **Spring AI 2.1.0**, **PostgreSQL 16**, **Thymeleaf**, **HTMX**, and **Tailwind CSS**.

It enables users to scan receipt images or paste raw invoice text, verify AI-extracted purchase and coverage details before saving, track deterministic warranty expiration timelines, log preventive maintenance records, and receive automated alerts before coverage lapses or service intervals come due.

---

## Key Features

- **Account Authentication & Strict Data Isolation:**
  - Email and password registration (`/register`) and sign-in (`/login`) powered by Spring Security and `BCryptPasswordEncoder`.
  - CSRF protection enabled across standard forms and HTMX requests (via `<meta>` CSRF headers).
  - Every `Appliance`, `MaintenanceRecord`, and `Alert` is scoped to the authenticated user's `user_id` at the repository and service layers.
- **AI Receipt & Invoice Extraction with Deterministic Guardrails:**
  - Drag-and-drop JPG/PNG receipt upload or raw invoice text input on the dashboard.
  - Uses Spring AI `ChatClient` with structured output (`ExtractedReceiptDto`) via Gemini's OpenAI-compatible Chat Completions API.
  - Never persists LLM output directly: extracted fields populate a pre-filled verification form, undergo Bean Validation (`@Valid`), and fall back gracefully to manual entry if the AI service times out, hits rate limits, or returns invalid data.
  - `warrantyExpiryDate`, `status` (`ACTIVE`, `EXPIRING_SOON`, `EXPIRED`), and `nextServiceDate` are computed deterministically by `WarrantyCalculator`.
- **Live Dashboard Search & Status Filtering:**
  - KPI summary cards (Total Assets, Active Warranties, Expiring Soon, Expired, Total Asset Value).
  - HTMX-powered live search and status filter pills (`All`, `Active`, `Expiring Soon`, `Expired`) updating the table fragment without full page reloads.
- **Preventive Maintenance History:**
  - Appliance detail view with warranty progress bar, coverage breakdown, and an inline service logging form.
  - Transactional maintenance logging (`MaintenanceService.logMaintenance`) persists the `MaintenanceRecord`, recalculates `nextServiceDate` from the latest service date, and clears resolved `SERVICE_DUE` alerts.
- **Automated Daily Scheduler & Idempotent Alerts:**
  - `@Scheduled` background job (`WarrantyMaintenanceScheduler`) and manual **Run Check Now** trigger on the dashboard.
  - Updates warranty statuses and creates idempotent alerts for warranties expiring within 30 days (`WARRANTY_EXPIRING`) and preventive maintenance due within 7 days (`SERVICE_DUE`), enforced in both application logic and PostgreSQL via `uq_alerts_appliance_type`.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & Build** | Java 21, Maven |
| **Backend Framework** | Spring Boot `4.1.3` (`webmvc`, `security`, `validation`, `data-jpa`, `thymeleaf`, `flyway`) |
| **AI Integration** | Spring AI `2.1.0` (`spring-ai-starter-model-openai`) targeting Gemini OpenAI-compatible API |
| **Database & Migrations** | PostgreSQL 16, Flyway (`V1__init_schema.sql`), Hibernate (`ddl-auto: validate`) |
| **Frontend** | Thymeleaf, `thymeleaf-extras-springsecurity6`, HTMX `2.0.4`, Tailwind CSS, Lucide Icons |
| **Local Infrastructure** | Docker Compose (`postgres:16-alpine`) |

---

## Architecture

WarrantyVault follows a layered Spring architecture with strict package boundaries under `com.warrantyvault`:

```text
com.warrantyvault
├── config/       SecurityFilterChain (SecurityConfig) & ChatClient bean (AiConfig)
├── security/     AuthenticatedUser, CustomUserDetailsService, CurrentUserProvider
├── controller/   Thymeleaf/HTMX web controllers & /api/v1 REST controllers
├── dto/          Immutable Java records for all request/response contracts
├── service/      Business logic, deterministic calculations, AI receipt parsing
├── scheduler/    Daily & on-demand warranty/service evaluation job
├── repository/   Spring Data JPA repositories with user-scoped ownership queries
├── entity/       JPA entities & enums (User, Appliance, MaintenanceRecord, Alert)
└── exception/    Domain exceptions, GlobalRestExceptionHandler, GlobalWebExceptionHandler
```

### Component Architecture Diagram

```mermaid
flowchart LR
    Browser["Browser (Thymeleaf + HTMX + Tailwind)"] -->|Session + CSRF| WebCtrl["Web Controllers"]
    ApiClient["API Client"] -->|Session + CSRF| RestCtrl["REST Controllers (/api/v1)"]

    WebCtrl --> Security["Spring Security + CurrentUserProvider"]
    RestCtrl --> Security

    WebCtrl --> Services["Service Layer"]
    RestCtrl --> Services
    Scheduler["WarrantyMaintenanceScheduler"] --> Services

    Services --> Calc["WarrantyCalculator"]
    Services --> AI["ReceiptExtractionService (Spring AI ChatClient)"]
    AI -->|HTTPS OpenAI-compatible API| Gemini["Google Gemini API"]

    Services --> Repos["JPA Repositories (user_id isolated)"]
    Repos --> DB[("PostgreSQL 16 + Flyway")]
```

### Database Schema (`V1__init_schema.sql`)

```mermaid
erDiagram
    USERS ||--o{ APPLIANCES : owns
    USERS ||--o{ MAINTENANCE_RECORDS : logs
    USERS ||--o{ ALERTS : receives
    APPLIANCES ||--o{ MAINTENANCE_RECORDS : tracks
    APPLIANCES ||--o{ ALERTS : triggers

    USERS {
        bigserial id PK
        varchar first_name
        varchar last_name
        varchar email UK
        varchar password_hash
        timestamptz created_at
    }

    APPLIANCES {
        bigserial id PK
        bigint user_id FK
        varchar item_name
        varchar brand
        varchar category
        varchar serial_number
        date purchase_date
        numeric purchase_price
        integer warranty_months
        date warranty_expiry_date
        integer service_interval_days
        date next_service_date
        varchar status
        text notes
    }

    MAINTENANCE_RECORDS {
        bigserial id PK
        bigint user_id FK
        bigint appliance_id FK
        date service_date
        numeric cost
        varchar technician
        text notes
    }

    ALERTS {
        bigserial id PK
        bigint user_id FK
        bigint appliance_id FK
        varchar alert_type
        varchar title
        text message
        date due_date
        boolean acknowledged
    }
```

---

## Core Workflows

### 1. AI Receipt Extraction & Verified Save Flow

```mermaid
sequenceDiagram
    actor User
    participant UI as Dashboard (HTMX)
    participant Ctrl as DashboardController
    participant AI as ReceiptExtractionService
    participant Gemini as Gemini API
    participant Svc as ApplianceService
    participant DB as PostgreSQL

    User->>UI: Upload JPG/PNG or paste invoice text
    UI->>Ctrl: POST /dashboard/extract-receipt (with CSRF header)
    Ctrl->>AI: extractReceipt(file, rawText)
    AI->>Gemini: ChatClient prompt + Media -> ExtractedReceiptDto
    alt Gemini succeeds
        Gemini-->>AI: Structured JSON
        AI-->>Ctrl: Sanitized ExtractedReceiptDto
    else Timeout / Rate limit / Parse error
        AI-->>Ctrl: Fallback banner + empty defaults
    end
    Ctrl-->>UI: Swap #appliance-form-container fragment
    User->>UI: Review/edit fields and click Save to Vault
    UI->>Ctrl: POST /dashboard/appliances (@Valid ApplianceRequest)
    Ctrl->>Svc: createAppliance(userId, request)
    Svc->>Svc: Compute expiryDate, status, nextServiceDate deterministically
    Svc->>DB: Persist Appliance + evaluate initial alerts
    Ctrl-->>UI: Redirect to /dashboard with toast
```

### 2. Preventive Maintenance & Alert Lifecycle

1. **Log Maintenance:** Submitting the service form on `/appliances/{id}` triggers `MaintenanceService.logMaintenance` inside `@Transactional`.
2. **Recalculate Schedule:** The service finds the most recent service date and computes `nextServiceDate = latestServiceDate + serviceIntervalDays`.
3. **Clear Stale Service Alerts:** If the recalculated `nextServiceDate` is more than 7 days out (or `null`), any existing `SERVICE_DUE` alert for that appliance is removed.
4. **Daily Check & Manual Trigger:** `WarrantyMaintenanceScheduler` runs daily at 06:00 (`warrantyvault.scheduler.daily-cron`) or on demand via **Run Check Now**, updating `ACTIVE` / `EXPIRING_SOON` / `EXPIRED` statuses and idempotently creating `WARRANTY_EXPIRING` (within 30 days) and `SERVICE_DUE` (within 7 days) alerts.

---

## Endpoints Overview

### Web Routes (Thymeleaf + HTMX)

| Method & Path | Description |
| :--- | :--- |
| `GET /login`, `POST /login` | User authentication (`email` + `password`) |
| `GET /register`, `POST /register` | Account registration with validation |
| `POST /logout` | Session invalidation |
| `GET /dashboard` | Main dashboard with KPIs, AI scanner, and asset list |
| `GET /dashboard/appliances-table` | HTMX partial for live search and status filter pills |
| `POST /dashboard/extract-receipt` | HTMX partial returning pre-filled verification form |
| `POST /dashboard/appliances` | Create appliance after user verification |
| `POST /dashboard/run-check` | Trigger immediate warranty & service check for current user |
| `GET /appliances/{id}` | Appliance detail view, warranty progress bar, and maintenance timeline |
| `POST /appliances/{id}/edit` | Update appliance details and recalculate dates |
| `POST /appliances/{id}/maintenance` | Log maintenance record and recalculate `nextServiceDate` |
| `POST /appliances/{id}/delete` | Delete appliance owned by current user |
| `GET /alerts`, `POST /alerts/{id}/acknowledge`, `POST /alerts/acknowledge-all` | View and acknowledge alerts |

### REST API (`/api/v1`)

| Method & Path | Description |
| :--- | :--- |
| `GET /api/v1/appliances?query=&status=` | Search/filter user's appliances |
| `GET /api/v1/appliances/{id}` | Get single appliance |
| `POST /api/v1/appliances` | Create appliance (`201 Created`) |
| `PUT /api/v1/appliances/{id}` | Update appliance |
| `DELETE /api/v1/appliances/{id}` | Delete appliance (`204 No Content`) |
| `GET /api/v1/appliances/{id}/maintenance` | List maintenance records for an appliance |
| `POST /api/v1/appliances/{id}/maintenance` | Log maintenance record (`201 Created`) |
| `POST /api/v1/appliances/extract-receipt` | Parse receipt image or text into structured DTO |
| `GET /api/v1/alerts` | List user's alerts |
| `POST /api/v1/alerts/{id}/acknowledge` | Acknowledge an alert (`204 No Content`) |

---

## Local Setup & Running

### Prerequisites

- Java 21+
- Maven 3.9+
- Docker & Docker Compose
- Google Gemini API key

### 1. Start PostgreSQL 16

```bash
docker compose up -d
```

### 2. Configure Environment Variables

**Linux / macOS (`bash` / `zsh`):**
```bash
export GEMINI_API_KEY="your-gemini-api-key"
export AI_MODEL="gemini-3.8-flash"
```

**Windows PowerShell:**
```powershell
$env:GEMINI_API_KEY = "your-gemini-api-key"
$env:AI_MODEL = "gemini-3.8-flash"
```

Optional database overrides (defaults shown): `DB_HOST=localhost`, `DB_PORT=5432`, `DB_NAME=warrantyvault`, `DB_USER=postgres`, `DB_PASSWORD=postgres`.

### 3. Run the Application

```bash
mvn clean spring-boot:run
```

Flyway will automatically apply `V1__init_schema.sql` on startup. Open `http://localhost:8080/register` to create an account and start tracking your assets.

### 4. Run Tests

```bash
mvn clean test
```
