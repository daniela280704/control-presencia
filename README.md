# Presence Control

[![CI - Presence Control](https://github.com/daniela280704/control-presencia/actions/workflows/ci.yml/badge.svg)](https://github.com/daniela280704/control-presencia/actions/workflows/ci.yml)

**Extraordinary Project — Software Engineering II (EII · ULPGC)**  
A complete **100% Java 17 multi-module Maven** attendance and presence control system featuring a **pure domain core**, a **Hexagonal Architecture backend (Javalin + SQLite + daily append-only event log)**, **three independent desktop frontend applications (Java Swing + FlatLaf)**, and a **unified desktop shell** communicating exclusively through an explicit **HTTP + JSON** contract.

---

## 1. Project Goal

The goal of this project is to design, implement, and verify an attendance and presence control system capable of:

1. **Recording attendance** (clock-ins and clock-outs) in a traceable, auditable way validated against domain coherence rules.
2. **Modeling and managing different schedule types** without mixing business rules with HTTP controllers or persistence classes:
   - **Continuous office schedule** (single uninterrupted daily time slot).
   - **Split schedule** for retail or restaurants (two or more daily non-overlapping slots with an unpaid midday break).
   - **Rotating shifts and on-call guards** for 24/7 coverage such as hospitals (morning, afternoon, overnight shifts crossing midnight, and 24-hour on-call guards with post-guard rest recommendations).
   - **Shift exceptions** (excused leaves, shift overrides, post-guard rest compensation) and a **work-center holiday calendar**.
3. **Monitoring schedule compliance and incidents** by employee, date, or date range: current presence board, expected vs. worked hours, deviations, late arrivals, early departures, missing clock-outs, absences, and full audit history.

---

## 2. Dependencies and Technical Requirements

The entire system requires only **JDK 17+** and **Maven 3.9+** (or IntelliJ IDEA with bundled Maven), with zero Node.js or external browser dependencies:

| Component | Technology / Version | Purpose |
| --- | --- | --- |
| **JDK** | **Java 17+** (tested with OpenJDK 17.0.21 & 27) | Language and runtime for backend and frontends |
| **Build Tool** | **Apache Maven 3.9+** (multi-module) | Compilation, module isolation, execution, and tests |
| **HTTP Server (backend)** | `io.javalin:javalin:6.3.0` | REST driving adapter |
| **JSON** | `jackson-databind` + `jackson-datatype-jsr310` `2.18.1` | ISO-8601 serialization for the HTTP + JSON contract |
| **Relational Persistence** | `org.xerial:sqlite-jdbc:3.47.1.0` | Portable SQLite driven adapter with zero external DB server |
| **Logging** | `org.slf4j:slf4j-simple:2.0.16` | Backend server logging |
| **Desktop UI (frontends)** | **Java Swing (`javax.swing`) + `com.formdev:flatlaf:3.5.4`** | Modern Look & Feel across all desktop modules |
| **HTTP Client (frontends)** | **`java.net.http.HttpClient`** (standard Java 17) | Replaceable `HttpPresenceGateway` adapter |
| **Automated Tests** | `org.junit.jupiter:junit-jupiter:5.11.3` | Unit, design-pattern, HTTP contract, and restart persistence tests |

---

## 3. How to Build and Run

### 3.1. Compile, run all tests, and install local modules

From the repository root `control-presencia/`:

```bash
mvn clean install
```

To compile and run all tests without installing artifacts locally:

```bash
mvn clean verify
```

### 3.2. Start the standalone backend (Port `8080`)

From a terminal:

```bash
mvn -pl backend exec:java
```

Or in **IntelliJ IDEA**: open `control-presencia/pom.xml` as a Maven project and click ▶ *Run* on `backend/.../ApplicationMain.java`.

On startup, the backend:
- Automatically initializes the SQLite schema at `data/presence-control.db`.
- Creates the daily append-only clock-event log directory at `data/events/YYYY/YYYYMMDD.log`.
- When the database is empty (`PRESENCE_CONTROL_SEED=true`), seeds **fictional sample data** (no real personal data): 3 schedules (Office continuous, Restaurant split, Hospital shifts/guards), 7 demo employees (including `emp-unassigned` for contract error testing), holidays, on-call guards/night shifts, and sample clock events.
- Exposes the health endpoint at `http://localhost:8080/api/health`.

### 3.3. Start the frontend (Unified Shell or 3 Standalone Apps)

The project provides **two launch modes** over the exact same 3 decoupled Swing + FlatLaf modules:

**Option A — Unified desktop application combining all 3 modules in one window (recommended for daily use and demos):**

```bash
# Terminal 2 — Unified desktop window (Clocking, Monitoring, and Schedules)
mvn -pl frontend-app exec:java
```

Or in **IntelliJ IDEA**: click ▶ *Run* on `frontend-app/.../PresenceDesktopMain.java`.

**Option B — Run each frontend module as an independent standalone window:**

```bash
# Terminal 2 — App 1: Attendance Clocking Terminal
mvn -pl frontend-clocking exec:java

# Terminal 3 — App 2: Presence Monitoring, Periods, Incidents & Audit
mvn -pl frontend-monitoring exec:java

# Terminal 4 — App 3: Schedules, Assignments, Guards & Holidays
mvn -pl frontend-schedules exec:java
```

| Frontend Module | Main Class | Responsibility |
| --- | --- | --- |
| **`frontend-app`** | `PresenceDesktopMain` | Unified desktop shell with collapsible left accordion sidebar (3 modules and their submodules) and automatic live sync |
| **`frontend-clocking`** | `ClockingMain` | Attendance clocking terminal (Clock In / Clock Out), live digital clock, visual manual date/time pickers, current status with applied rule, and clock event history |
| **`frontend-monitoring`** | `MonitoringMain` | Daily presence board with KPIs, person & period report with CSV/JSON export, auditable incident management (filters + Justify + Resolve), and audit trail |
| **`frontend-schedules`** | `SchedulesMain` | Full CRUD (`POST`/`GET`/`PUT`/`DELETE`) for schedules (continuous, split, shifts/guards) with separated list/form views, employees & assignments, guards/exceptions, and holidays |

### 3.4. Configurable Parameters (No Hardcoded Absolute Paths)

All ports, paths, and URLs accept CLI flags, environment variables, or JVM system properties (`-D...`), with portable relative defaults:

| CLI Flag | Environment Variable / `-D` | Default Value | Description |
| --- | --- | --- | --- |
| `--port=8080` | `PRESENCE_CONTROL_PORT` / `PORT` | `8080` | REST backend HTTP port |
| `--db=data/presence-control.db` | `PRESENCE_CONTROL_DB` | `data/presence-control.db` | Relative path to the SQLite database file |
| `--log-dir=data/events` | `PRESENCE_CONTROL_EVENT_LOG_DIR` | `data/events` | Directory for daily append-only event logs |
| `--seed=true` | `PRESENCE_CONTROL_SEED` | `true` | Idempotent initial sample data seeding |
| `--server=http://localhost:8080` | `PRESENCE_CONTROL_API_URL` | `http://localhost:8080/api` | Backend base URL for any frontend |

Example running on port `9090`:

```bash
mvn -pl backend exec:java -Dexec.args="--port=9090"
mvn -pl frontend-app exec:java -Dexec.args="--server=http://localhost:9090"
```

---

## 4. Repository Structure and Maven Modules

Splitting the system into **7 Maven modules** enforces at compile time that the domain is 100% pure Java and that no frontend can access the backend implementation or SQLite directly:

```text
control-presencia/
├── .github/
│   └── workflows/
│       ├── ci.yml                              # CI: multi-module build, JUnit 5 tests & hexagonal boundary guard
│       └── release.yml                         # CD: automated GitHub Release publishing on v*.*.* tags
├── pom.xml                                     # Parent multi-module POM (Java 17)
├── .gitignore
├── README.md
├── docs/
│   └── screenshots/                            # Required screenshots of the desktop apps & incidents view
├── presence-core/                              # Module 1: 100% pure Java domain (0 external dependencies)
│   └── src/
│       ├── main/java/software/ulpgc/presence/domain/
│       │   ├── model/                          # Employee, Schedule, TimeSlot, ScheduleAssignment, ShiftException, Holiday, ClockEvent, Incident, DailyAttendanceSummary, PeriodAttendanceReport, AuditEntry
│       │   ├── rule/                           # ScheduleEvaluationRule, ContinuousScheduleRule, SplitScheduleRule, ShiftGuardScheduleRule, ScheduleRuleRegistry
│       │   ├── service/                        # AttendanceCalculator
│       │   └── exception/                      # DomainException, ErrorCode & domain-specific exceptions
│       └── test/java/software/ulpgc/presence/domain/
│           └── ScheduleRulesDomainTest.java
├── backend/                                    # Module 2: Hexagonal Backend (REST API + SQLite + Daily Log)
│   └── src/
│       ├── main/java/software/ulpgc/presence/
│       │   ├── application/
│       │   │   ├── port/in/                    # 7 driving ports (use cases)
│       │   │   ├── port/out/                   # Repositories, TrackingEventFileStore & ClockEventObserver
│       │   │   └── service/                    # Use-case services, AuditRecorder, AuditingRegisterClockEventDecorator, ClockEventPublisher, FileLogClockEventObserver
│       │   └── infrastructure/
│       │       ├── adapter/in/http/            # PresenceHttpServer, 7 Controllers & JSON DTOs
│       │       ├── adapter/out/persistence/
│       │       │   ├── sqlite/                 # SqliteConnectionProvider, SqliteSchemaInitializer & SQLite repositories
│       │       │   └── file/                   # DailyLogFileEventStore (daily append-only log files)
│       │       └── config/                     # AppConfig, SampleDataSeeder, PresenceBackendApplication, ApplicationMain
│       └── test/java/software/ulpgc/presence/
│           ├── application/DesignPatternsUnitTest.java
│           └── integration/
│               ├── PersistenceRestartIntegrationTest.java
│               └── HttpApiContractIntegrationTest.java
├── frontend-common/                            # Module 3: Replaceable port, HttpPresenceGateway, Command & FlatLaf UI Kit
│   └── src/
│       ├── main/java/software/ulpgc/presence/frontend/common/
│       │   ├── port/                           # PresenceGateway, GatewayPayloads, ApiContractException
│       │   ├── adapter/http/                   # HttpPresenceGateway (java.net.http.HttpClient + Jackson)
│       │   ├── command/                        # Command, CommandBus (Command pattern + SwingWorker)
│       │   ├── config/                         # FrontendConfig (--server=...)
│       │   └── ui/                             # UiTheme, UiFormatters, AppHeaderPanel, FeedbackBanner, BadgeTableCellRenderer, PresenceModuleView, DatePickerField, TimePickerField, DateTimePickerField, TimeCellEditor, ResponsiveTable, WrapLayout
│       └── test/java/software/ulpgc/presence/frontend/common/
│           └── HttpPresenceGatewayTest.java
├── frontend-clocking/                          # Module 4 (App 1): ClockingMain + ClockingFrame (standalone or embeddable)
├── frontend-monitoring/                        # Module 5 (App 2): MonitoringMain + MonitoringFrame (standalone or embeddable)
├── frontend-schedules/                         # Module 6 (App 3): SchedulesMain + SchedulesFrame (standalone or embeddable)
└── frontend-app/                               # Module 7 (Unified Shell): PresenceDesktopMain + PresenceDesktopFrame (hosts all 3 modules)
```

---

## 5. System Architecture

The system cleanly decouples presentation, communication, business logic, and persistence. **No frontend depends on the `backend` module or `sqlite-jdbc`**; every interaction flows through the replaceable `PresenceGateway` port and its `HttpPresenceGateway` adapter over HTTP + JSON.

```mermaid
flowchart LR
    subgraph Frontends["Independent Frontend Applications (Java 17 · Swing + FlatLaf)"]
        F1["App 1: frontend-clocking<br/>(ClockingMain)"]
        F2["App 2: frontend-monitoring<br/>(MonitoringMain)"]
        F3["App 3: frontend-schedules<br/>(SchedulesMain)"]
        CMD["Command Pattern<br/>CommandBus + Command"]
        GW["Replaceable Adapter<br/>PresenceGateway ← HttpPresenceGateway"]
        F1 --> CMD
        F2 --> CMD
        F3 --> CMD
        CMD --> GW
    end

    subgraph Backend["Standalone Backend (Java 17 · localhost:8080)"]
        API["HTTP + JSON REST API<br/>(Javalin Controllers + DTOs)"]
        APP["Use Cases + Pure Domain<br/>(backend + presence-core)"]
        API --> APP
    end

    subgraph Persistence["Persistence & Traceability"]
        DB[("SQLite<br/>data/presence-control.db")]
        LOG["Daily Append-Only Log<br/>data/events/YYYY/YYYYMMDD.log"]
    end

    GW -- "HTTP + JSON<br/>(/api/*)" --> API
    APP --> DB
    APP --> LOG
```

---

## 6. Backend Internal Architecture (Hexagonal Architecture)

The backend applies **Hexagonal Architecture (Ports & Adapters)** with strictly inward-pointing dependencies (automatically enforced by GitHub Actions):

- **`presence-core` (`domain`)**: 100% pure Java with zero Javalin, Jackson, JDBC, or Swing dependencies. Houses immutable domain records, semantic exceptions (`ErrorCode`), `AttendanceCalculator`, and explicit schedule evaluation rules using the *Strategy* pattern (`ScheduleEvaluationRule` + `ScheduleRuleRegistry`).
- **`backend` (`application`)**: Defines **driving ports** (`port/in`, use cases) and **driven ports** (`port/out`, persistence, audit, and observer contracts), along with use-case services, the auditing decorator (`AuditingRegisterClockEventDecorator`), and the event publisher (`ClockEventPublisher`).
- **`backend` (`infrastructure`)**:
  - **Driving adapters (`adapter/in/http`)**: Javalin controllers (`ClockController`, `AttendanceQueryController`, `ScheduleController`, `EmployeeController`, `IncidentController`, `HolidayController`, `AuditController`), request DTOs, and centralized translation of `DomainException` into structured HTTP error responses (`ApiErrorResponse`).
  - **Driven adapters (`adapter/out/persistence`)**: SQLite implementations of all repository ports plus `DailyLogFileEventStore` for immutable daily log files.
  - **Composition Root (`PresenceBackendApplication`)**: Wires concrete adapters to ports and injects dependencies at startup.

```mermaid
flowchart TB
    subgraph In["Driving Adapters (backend · infrastructure.adapter.in.http)"]
        HTTP["PresenceHttpServer + Controllers + DTOs"]
    end

    subgraph App["Application Layer (backend · application)"]
        PIN["Driving Ports (port.in)<br/>RegisterClockEventUseCase · QueryAttendanceUseCase<br/>ManageSchedulesUseCase · ManageIncidentsUseCase<br/>ManageEmployeesUseCase · ManageHolidaysUseCase · QueryAuditLogUseCase"]
        DEC["Auditing Decorator (service)<br/>AuditingRegisterClockEventDecorator"]
        SVC["Use-Case Services (service)<br/>RegisterClockEventService · QueryAttendanceService<br/>ManageSchedulesService · ManageIncidentsService · AuditRecorder"]
        OBS["Observer Pattern (port.out / service)<br/>ClockEventPublisher → ClockEventObserver<br/>FileLogClockEventObserver"]
        POUT["Driven Ports (port.out)<br/>EmployeeRepository · ScheduleRepository · ClockEventRepository<br/>IncidentRepository · HolidayRepository · AuditLogRepository<br/>TrackingEventFileStore"]
    end

    subgraph Dom["Domain Core (presence-core · domain — 100% Pure Java)"]
        CALC["AttendanceCalculator"]
        RULES["ScheduleRuleRegistry<br/>ContinuousScheduleRule · SplitScheduleRule · ShiftGuardScheduleRule"]
        MODEL["Entities & Value Objects<br/>Employee · Schedule · TimeSlot · ClockEvent · Incident · Holiday"]
    end

    subgraph Out["Driven Adapters (backend · infrastructure.adapter.out.persistence)"]
        SQL["SQLite Repositories (sqlite.*)"]
        FILE["DailyLogFileEventStore (file.*)"]
    end

    HTTP --> PIN
    PIN -. decorated by .-> DEC
    DEC --> SVC
    PIN -. implemented by .-> SVC
    SVC --> OBS
    OBS --> POUT
    DEC --> POUT
    SVC --> CALC
    CALC --> RULES
    CALC --> MODEL
    SVC --> POUT
    SQL -. implement .-> POUT
    FILE -. implements .-> POUT
```

### 6.1. Software Engineering II Principles & Design Patterns Applied

The design explicitly applies the course's core software design principles and patterns:

| Category | Principle / Pattern | Concrete Location in the Codebase |
| --- | --- | --- |
| **Foundations** | High cohesion, low coupling, modularity, abstraction & clean expressive code | 7 isolated Maven modules (`presence-core`, `backend`, `frontend-common`, 3 standalone Swing modules, and unified shell `frontend-app`) |
| **SOLID** | **SRP** (Single Responsibility) | Dedicated rule classes per schedule type; auditing and file logging extracted out of `RegisterClockEventService` |
| **SOLID** | **OCP** (Open/Closed) & **Polymorphism** | `ScheduleEvaluationRule` + `ScheduleRuleRegistry` in domain; `Command` + `CommandBus` in Swing frontends |
| **SOLID** | **LSP** (Liskov Substitution) | Every implementation of `ScheduleEvaluationRule`, `*Repository`, `ClockEventObserver`, `PresenceGateway`, or `RegisterClockEventUseCase` is interchangeable |
| **SOLID** | **ISP** (Interface Segregation) | Focused ports in `port/in` (7) and `port/out` (10), avoiding monolithic interfaces |
| **SOLID** | **DIP** (Dependency Inversion) & **DI** | `presence-core`, `application`, and all Swing frontends depend only on abstractions; wired in `PresenceBackendApplication` and `*Main` entry points |
| **Other Principles** | **Composition over Inheritance**, **Immutability**, **Law of Demeter**, **Design by Contract** | Immutable Java `record` entities, constructor invariant validation, explicit Java & HTTP+JSON contracts |
| **Creational Pattern** | **Factory Method** | `ScheduleRuleRegistry.withDefaultRules()`, `AppConfig.fromArgsAndEnvironment()`, `FrontendConfig.fromArgsAndEnvironment()` |
| **Structural Pattern** | **Adapter** | Javalin controllers (`adapter/in/http`), SQLite repositories (`adapter/out/persistence/sqlite`), and `HttpPresenceGateway` (`java.net.http.HttpClient`) in `frontend-common` |
| **Structural Pattern** | **Decorator** | `AuditingRegisterClockEventDecorator` wraps `RegisterClockEventUseCase` to add audit logging without violating SRP |
| **Behavioral Pattern** | **Command** | `Command` (`void execute()`) + `CommandBus` in `frontend-common` decoupling user actions from Swing views, plus immutable use-case command records |
| **Behavioral Pattern** | **Observer** | `ClockEventPublisher` + `ClockEventObserver` + `FileLogClockEventObserver` (avoids circular dependencies via DIP) |
| **Functional Style** | **Streams & Iterator** | `java.util.stream` pipelines and primitive streams (`mapToLong(...).sum()`) across `AttendanceCalculator`, rules, and frontends |

---

## 7. Data Model and Traceability

The SQLite relational schema models employees, schedules, time slots, period assignments, shift exceptions/guards, holidays, clock events, incidents, and audit entries:

```mermaid
erDiagram
    EMPLOYEES ||--o{ SCHEDULE_ASSIGNMENTS : has
    SCHEDULES ||--|{ SCHEDULE_SLOTS : defines
    SCHEDULES ||--o{ SCHEDULE_ASSIGNMENTS : assigned_in
    EMPLOYEES ||--o{ SHIFT_EXCEPTIONS : receives
    EMPLOYEES ||--o{ CLOCK_EVENTS : records
    EMPLOYEES ||--o{ INCIDENTS : generates

    EMPLOYEES {
        TEXT id PK
        TEXT code UK
        TEXT full_name
        TEXT department
        TEXT work_center
        TEXT role
        INTEGER active
    }
    SCHEDULES {
        TEXT id PK
        TEXT code UK
        TEXT name
        TEXT type
        TEXT work_center
        TEXT working_days
        INTEGER grace_minutes
    }
    SCHEDULE_SLOTS {
        INTEGER id PK
        TEXT schedule_id FK
        TEXT label
        TEXT start_time
        TEXT end_time
        INTEGER crosses_midnight
    }
    SCHEDULE_ASSIGNMENTS {
        TEXT id PK
        TEXT employee_id FK
        TEXT schedule_id FK
        TEXT start_date
        TEXT end_date
        TEXT notes
    }
    SHIFT_EXCEPTIONS {
        TEXT id PK
        TEXT employee_id FK
        TEXT date
        TEXT type
        TEXT slot_label
        TEXT slot_start
        TEXT slot_end
        INTEGER crosses_midnight
        TEXT reason
    }
    HOLIDAYS {
        TEXT id PK
        TEXT date
        TEXT name
        TEXT work_center
    }
    CLOCK_EVENTS {
        TEXT id PK
        TEXT employee_id FK
        TEXT timestamp
        TEXT event_type
        TEXT origin
        TEXT work_center
        TEXT notes
        TEXT recorded_at
    }
    INCIDENTS {
        TEXT id PK
        TEXT employee_id FK
        TEXT date
        TEXT type
        TEXT status
        TEXT description
        INTEGER deviation_minutes
        TEXT justification
        TEXT justified_by
        TEXT justified_at
    }
    AUDIT_LOG {
        TEXT id PK
        TEXT timestamp
        TEXT actor
        TEXT action
        TEXT entity_type
        TEXT entity_id
        TEXT details
    }
```

In addition to SQLite, every clock event is written **append-only** to `data/events/YYYY/YYYYMMDD.log` (TSV format with UTC recorded timestamp, event ID, employee code, clock timestamp, `IN`/`OUT` type, origin, and work center), providing dual auditable traceability.

---

## 8. Supported Schedule Types and Examples

Each schedule type encapsulates its business rules in a dedicated `ScheduleEvaluationRule` registered in `ScheduleRuleRegistry`, avoiding scattered conditionals across the codebase:

### 8.1. Continuous Schedule (`CONTINUOUS` — `ContinuousScheduleRule`)
- **Seeded example (`SCH-OFF-01` — Central Office)**: Monday to Friday, single slot `08:00–15:00` (420 min), `10 min` grace period.
- **Implemented rules**:
  - Enforces the invariant of exactly 1 same-day slot.
  - Clock-in after `08:10` generates `LATE_ARRIVAL` with exact delay minutes.
  - Clock-out before `14:55` (5 min tolerance) generates `EARLY_DEPARTURE`.
  - An unclosed clock-in more than 30 min past slot end (`15:30`) marks `PENDING_CLOCK_OUT` and raises `MISSING_CLOCK_OUT`.
  - No clock events after `08:10` marks `ABSENT` and raises `ABSENCE`.
  - Exceeding the 420 expected minutes by more than 30 min raises `OVERTIME`.

### 8.2. Split Schedule (`SPLIT` — `SplitScheduleRule`)
- **Seeded example (`SCH-RES-01` — Atlantic Restaurant)**: Daily, 2 non-overlapping slots: `Midday service (11:00–15:30)` and `Evening service (19:00–23:30)` (540 min total).
- **Implemented rules**:
  - Enforces the invariant of at least 2 non-overlapping slots.
  - Pairs each `IN/OUT` interval with its matching slot and **excludes the unpaid midday break (15:30–19:00)** from worked time.
  - Evaluates late arrivals, early departures, missing clock-outs, and absences **independently per slot**.

### 8.3. Rotating Shifts & On-Call Guards (`SHIFT_GUARD` — `ShiftGuardScheduleRule`)
- **Seeded example (`SCH-HOS-01` — Insular Hospital)**: 24/7 coverage with 4 slot templates:
  - `Morning Shift`: `08:00–15:00` (420 min)
  - `Afternoon Shift`: `15:00–22:00` (420 min)
  - `Night Shift`: `22:00–08:00 (+1 day)` (`crossesMidnight = true`, 600 min)
  - `24h On-Call Guard`: `08:00–08:00 (+1 day)` (`crossesMidnight = true`, 1440 min)
- **Implemented rules**:
  - Pairs an `IN` event on day `D` with its corresponding `OUT` event on the morning of day `D+1` without triggering false errors on day `D+1`.
  - Supports explicit `GUARD_DUTY` (on-call guard), `SHIFT_OVERRIDE` (night shift or one-off shift change), `REST_COMPENSATION` (post-guard rest), and `JUSTIFIED_LEAVE` (excused leave).
  - Displays `ON_GUARD` while clocked into an active guard duty; completing a guard of `>= 16h` activates `postGuardRestRecommended = true`.
  - Supports holiday coverage by flagging `holidayWorked = true`.

---

## 9. HTTP + JSON Communication Contract

All requests and responses use `Content-Type: application/json; charset=UTF-8` (except CSV exports returning `text/csv`).

### 9.1. Main Endpoints

| Method | Path | Description | Success Code |
| --- | --- | --- | --- |
| `GET` | `/api/health` | Backend health check | `200` |
| `GET` | `/api/employees` | List employees | `200` |
| `GET` | `/api/employees/{id}` | Get employee by ID | `200` |
| `POST` | `/api/employees` | Create demo employee | `201` |
| `POST` | `/api/clock-events` | Record clock event (`IN` / `OUT`) and return updated daily summary | `201` |
| `GET` | `/api/clock-events` | List clock events (`?employeeId=&from=&to=` or `?limit=50`) | `200` |
| `GET` | `/api/attendance/current` | Daily team presence board (`?date=YYYY-MM-DD`) | `200` |
| `GET` | `/api/attendance/daily` | Daily summary for one employee (`?employeeId=&date=`) | `200` |
| `GET` | `/api/attendance/period` | Period report for one employee (`?employeeId=&from=&to=`) | `200` |
| `GET` | `/api/reports/export` | Export period report (`?employeeId=&from=&to=&format=csv\|json`) | `200` |
| `GET` | `/api/schedules` | List configured schedules | `200` |
| `GET` | `/api/schedules/{id}` | Get schedule details by ID | `200` |
| `POST` | `/api/schedules` | Create schedule (`CONTINUOUS`, `SPLIT`, `SHIFT_GUARD`) | `201` |
| `PUT` | `/api/schedules/{id}` | Update schedule | `200` |
| `DELETE` | `/api/schedules/{id}` | Delete schedule | `204` |
| `GET` / `POST` | `/api/assignments` | List / assign schedule to employee for `[startDate, endDate]` | `200` / `201` |
| `GET` / `POST` / `DELETE` | `/api/shift-exceptions` | Manage 24h guards, shift overrides, leaves, and post-guard rest | `200` / `201` / `204` |
| `GET` / `POST` / `DELETE` | `/api/holidays` | Manage global or work-center holiday calendar | `200` / `201` / `204` |
| `GET` | `/api/incidents` | Query filtered incidents (`?employeeId=&from=&to=&type=&status=`) | `200` |
| `PATCH` | `/api/incidents/{id}/justify` | Justify an incident with audit trail | `200` |
| `PATCH` | `/api/incidents/{id}/resolve` | Mark an incident as resolved | `200` |
| `GET` | `/api/audit-logs` | Query audit log history (`?limit=60`) | `200` |

### 9.2. Request & Response Examples

**Record clock event — `POST /api/clock-events`**
```json
{
  "employeeId": "emp-office-01",
  "type": "IN",
  "timestamp": "2026-12-09T08:04:00",
  "origin": "KIOSK",
  "notes": "On-time arrival"
}
```
Response `201 Created`:
```json
{
  "event": {
    "id": "CLK-A1B2C3D4",
    "employeeId": "emp-office-01",
    "timestamp": "2026-12-09T08:04:00",
    "type": "IN",
    "origin": "KIOSK",
    "workCenter": "CENTRAL_OFFICE",
    "notes": "On-time arrival",
    "recordedAt": "2026-12-09T08:04:01Z"
  },
  "dailySummary": {
    "employeeId": "emp-office-01",
    "status": "PRESENT",
    "expectedMinutes": 420,
    "workedMinutes": 0,
    "ruleApplied": "ContinuousScheduleRule"
  }
}
```

**Create or update split schedule — `POST /api/schedules` / `PUT /api/schedules/{id}`**
```json
{
  "code": "SCH-SHOP-01",
  "name": "Downtown Shop - Split Shift",
  "description": "Morning and afternoon blocks with unpaid break",
  "type": "SPLIT",
  "workCenter": "ATLANTIC_RESTAURANT",
  "workingDays": ["TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"],
  "slots": [
    { "label": "Morning", "startTime": "10:00", "endTime": "14:00", "crossesMidnight": false },
    { "label": "Afternoon", "startTime": "17:00", "endTime": "21:00", "crossesMidnight": false }
  ],
  "graceMinutes": 10,
  "actor": "schedule-admin"
}
```

### 9.3. Error Contract

Every domain exception is returned in a uniform JSON format that `HttpPresenceGateway` automatically translates into `ApiContractException`:

```json
{
  "timestamp": "2026-12-09T10:15:00Z",
  "status": 409,
  "errorCode": "INCOHERENT_CLOCK_EVENT",
  "message": "Cannot record a clock-out without an open clock-in first.",
  "path": "/api/clock-events"
}
```

| HTTP | `errorCode` | Covered Scenario |
| --- | --- | --- |
| `400` | `INVALID_DATA` | Missing fields, malformed dates/times, or overlapping schedule slots |
| `404` | `EMPLOYEE_NOT_FOUND` | Unknown employee when clocking or querying |
| `404` | `SCHEDULE_NOT_FOUND` / `RESOURCE_NOT_FOUND` | Unknown schedule, incident, exception, or holiday |
| `409` | `DUPLICATE_CLOCK_EVENT` | Duplicate clock event (same type within 120s or identical timestamp) |
| `409` | `INCOHERENT_CLOCK_EVENT` | Clock-out without prior clock-in, double open clock-in, or invalid interval |
| `422` | `SCHEDULE_NOT_ASSIGNED` | Employee with no assigned schedule or shift exception |
| `422` | `DATE_OUT_OF_PERIOD` | Clock event outside active assignment period or invalid range `from > to` |

---

## 10. Original Feature Additions & Justification

A cohesive set of extensions tailored to real HR and multi-site operations has been incorporated:

1. **Auditable incident justification and resolution workflow (without mutating original clock events)**:
   - Original clock records remain **immutable** for legal and audit compliance. When an incident (`LATE_ARRIVAL`, `EARLY_DEPARTURE`, `ABSENCE`, `MISSING_CLOCK_OUT`) is detected, a supervisor can **justify** (`PATCH /api/incidents/{id}/justify`) or **resolve** (`PATCH /api/incidents/{id}/resolve`) it with reason and reviewer metadata.
   - Every change is recorded in `audit_log` and updates compliance status without altering raw clock events.
2. **Work-center holiday calendar**:
   - Supports global (`ALL`) or site-specific holidays (`CENTRAL_OFFICE`, `ATLANTIC_RESTAURANT`, `INSULAR_HOSPITAL`).
   - Prevents false absences in office environments by evaluating the day as `HOLIDAY` (0 expected hours), while in hospitals, working a holiday guard or shift tracks `holidayWorked = true` in period reports.
3. **Reproducible report exports (CSV & JSON)**:
   - From `frontend-monitoring` (`GET /api/reports/export?format=csv|json`), supervisors can save daily summaries and deviations for any employee and period to disk for payroll or external audits.

---

## 11. Application Screenshots

### 11.0. Unified Desktop Application (`frontend-app` · `PresenceDesktopMain`)
Shows the unified desktop shell with a **collapsible left accordion sidebar** hosting all three modules (*Attendance Clocking*, *Presence & Incidents*, *Schedules & Guards*) and their submodules, minimalist header with sidebar toggle, live status pill (`● Connected`), and automatic background synchronization.

![Unified desktop application](docs/screenshots/05-unified-desktop-app.png)

### 11.1. App 1 — Attendance Clocking Terminal (`frontend-clocking` · `ClockingMain`)
Shows the Swing + FlatLaf clocking terminal (live digital clock, employee & origin selection, manual date/time mode with visual calendar and time pickers, Clock In / Clock Out actions) and the status/history view showing the applied domain rule and persistent clock log.

![Attendance clocking terminal](docs/screenshots/01-attendance-clocking.png)

### 11.2. App 2 — Presence Monitoring & Incidents (`frontend-monitoring` · `MonitoringMain`)
Shows the daily presence board with KPI cards, work-center filter, visibility across all three schedule types (continuous, split, shifts & guards), deviations, and quick drill-down to period reports.

![Presence monitoring board](docs/screenshots/02-presence-monitoring.png)

View of the **Incidents & Justifications** tab (original extension), with employee/date/type/status filters and automatically detected incidents ready to justify or resolve with full audit traceability:

![Incidents and justifications](docs/screenshots/04-incidents-and-audit.png)

### 11.3. App 3 — Schedules, Shifts & On-Call Guards (`frontend-schedules` · `SchedulesMain`)
Shows the configured schedules table with schedule-type badges and dedicated actions (**+ New Schedule**, **Edit**, **Delete**) opening the form view with quick presets (Office Continuous, Restaurant Split, Hospital 24h) and visual slot editor supporting midnight-crossing shifts.

![Schedules and guards management](docs/screenshots/03-schedule-management.png)

---

## 12. Verification Performed

### 12.1. Automated Test Suite (`mvn clean verify`)

A suite of **16 JUnit 5 tests** across the modules verifies pure domain logic, design patterns, persistence across restarts, the HTTP contract, and the client gateway adapter:

- **`presence-core` — `ScheduleRulesDomainTest` (6 tests)**:
  - On-time continuous shift (`COMPLETED`, 420/420 min, 0 incidents).
  - Continuous shift with late arrival + early departure (`INCIDENT`, `LATE_ARRIVAL` + `EARLY_DEPARTURE`).
  - Split shift excluding the unpaid midday break and detecting delay only in the evening slot (`SplitScheduleRule`).
  - 24-hour hospital guard crossing midnight on a holiday (`1445/1440 min`, `guardDuty = true`, `postGuardRestRecommended = true`, `holidayWorked = true`).
  - Office holiday evaluated as `HOLIDAY` without generating a false absence.
  - Domain invariant rejection when creating a split schedule with overlapping slots (`InvalidDataException`).
- **`backend` — `DesignPatternsUnitTest` (2 tests)**:
  - **Observer** pattern verification (`ClockEventPublisher` notifying multiple decoupled subscribers).
  - **Decorator** pattern verification (`AuditingRegisterClockEventDecorator` recording audit logs while wrapping `RegisterClockEventUseCase`).
- **`backend` — `PersistenceRestartIntegrationTest` (1 test)**:
  - Starts the backend, creates an employee, schedule, assignment, and late clock events; **completely stops the backend**, starts a fresh instance against the same SQLite database, and verifies that schedules, clock events, incidents, audit entries, and the daily file `events/2026/20261116.log` persist intact.
- **`backend` — `HttpApiContractIntegrationTest` (4 tests)**:
  - Launches the real HTTP server on an ephemeral port and verifies `/api/health`, the 3 seeded schedules, all 6 error contract cases (`404 EMPLOYEE_NOT_FOUND`, `422 SCHEDULE_NOT_ASSIGNED`, `422 DATE_OUT_OF_PERIOD`, `409 INCOHERENT_CLOCK_EVENT`, `409 DUPLICATE_CLOCK_EVENT`, `400 INVALID_DATA`), the `PATCH /api/incidents/{id}/justify` and `/resolve` workflow with `from`/`to` filters, CSV report download (`GET /api/reports/export?format=csv`), and full schedule CRUD (`POST`, `GET /api/schedules/{id}`, `PUT`, `DELETE`).
- **`frontend-common` — `HttpPresenceGatewayTest` (3 tests)**:
  - Verifies `/api/health` deserialization against an embedded HTTP server, translation of HTTP error responses into `ApiContractException`, `--server=` normalization in `FrontendConfig`, and execution via the `Command` pattern.

### 12.2. Reproducible Manual Verification

1. Build and install all modules: `mvn clean install`.
2. Start the backend: `mvn -pl backend exec:java` (or ▶ `ApplicationMain` in IntelliJ).
3. Start the unified desktop app (`mvn -pl frontend-app exec:java`, or ▶ `PresenceDesktopMain` in IntelliJ) — or run each module independently (`frontend-schedules`, `frontend-clocking`, `frontend-monitoring`).
4. In **Schedules & Guards**: verify the 3 seeded schedules (`SCH-OFF-01`, `SCH-RES-01`, `SCH-HOS-01`), click **+ New Schedule**, create a schedule, edit it (**Edit**), and delete it (**Delete**).
5. In **Attendance Clocking**:
   - Select an employee, enable manual date/time using the visual calendar and time pickers, click **Clock In** and **Clock Out**, and verify immediate updates under **Status & Recent Clocks**.
   - Exercise predictable human-readable errors: clock with `EMP-999` (*No schedule assigned*), pick a date in `2020` (*Date out of period*), clock out without a prior clock-in, or clock in twice in a row (*Duplicate clock event*). The `404 EMPLOYEE_NOT_FOUND` case is additionally verified by `HttpApiContractIntegrationTest`.
6. In **Presence & Incidents**:
   - Inspect the daily presence board, double-click an employee row to open their period report, and export CSV/JSON.
   - Open **Incidents & Justifications**, justify or resolve an incident, and verify the resulting entry in **Audit Trail**.
7. Stop the backend (`Ctrl+C`) and restart it: automatic synchronization reconnects (`● Connected`) and confirms all schedules, clock events, incidents, and audit entries persist in SQLite.

### 12.3. GitFlow Workflow & Continuous Integration (GitHub Actions)

The repository follows **GitFlow** paired with automated **GitHub Actions** pipelines:

- **Permanent branches**: `main` (stable evaluable release branch, tagged `vX.Y.Z`) and `develop` (continuous integration).
- **Supporting branches**: `feature/*`, `bugfix/*`, `release/*`, `hotfix/*`.
- **Workflows (`.github/workflows/`)**:
  - **`ci.yml` (`CI - Presence Control`)**: triggered on `push` (`main`, `develop`, `feature/**`, `bugfix/**`, `release/**`, `hotfix/**`) and `pull_request` into `main` and `develop`. Runs:
    1. **`build-and-test`**: `mvn -B clean verify` across all 7 Java 17 modules and publishes `surefire-reports`.
    2. **`architecture-check`**: automated `git grep` verification of every hexagonal dependency boundary (`presence-core` pure, `backend/application` framework-free, `backend` Swing-free, frontends free of SQLite/backend imports) and repository hygiene (no tracked binaries or `.db` files).
  - **`release.yml` (`Release - GitFlow Tag`)**: on every `v*.*.*` tag push, runs `mvn -B clean verify` and publishes a GitHub Release attaching all module `.jar` artifacts with generated release notes.

---

## 13. Known Limitations

- **Authentication & RBAC**: JWT authentication and role-based access control are not implemented; the `actor` field on administrative actions is supplied declaratively for auditing. In production, an OAuth2/OIDC security adapter would sit in front of the HTTP controllers.
- **Concurrency**: SQLite with `busy_timeout = 5000` handles local or small-team workloads well, but high-concurrency multi-terminal deployments should swap the driven persistence adapter to PostgreSQL while implementing the exact same `application.port.out` interfaces.
- **Advanced Labor Rules**: Annual hour banks, night/holiday payroll differentials, and automatic cyclic shift rotations (e.g., 6x4 patterns) are not modeled beyond schedule templates and per-date shift exceptions/guards.
- **Time Zones**: The system assumes a single consistent local time zone shared between terminals and the backend (`LocalDateTime` for official work-center timestamps and UTC `Instant` for auditable `recordedAt` timestamps).
