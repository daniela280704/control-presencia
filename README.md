# Control de Presencia

[![CI - Control de Presencia](https://github.com/daniela280704/control-presencia/actions/workflows/ci.yml/badge.svg)](https://github.com/daniela280704/control-presencia/actions/workflows/ci.yml)

**Proyecto extraordinario — Ingeniería del Software II (EII · ULPGC)**  
Sistema completo de control de presencia **100 % Java 17 (proyecto multi-módulo Maven)** con **dominio puro**, **backend en Arquitectura Hexagonal (Javalin + SQLite + registro append-only diario)** y **tres aplicaciones frontend independientes de escritorio (Java Swing + FlatLaf)** comunicadas exclusivamente mediante un contrato explícito **HTTP + JSON**.

---

## 1. Objetivo de la entrega

El objetivo de este proyecto es diseñar, implementar y verificar un sistema de control de presencia capaz de:

1. **Registrar asistencia** (entradas y salidas) de forma trazable, auditable y validada contra reglas de coherencia.
2. **Modelar y administrar distintos tipos de horario** sin mezclar la lógica de negocio con controladores HTTP ni clases de persistencia:
   - **Horario corrido** de oficina (jornada continua de un tramo).
   - **Horario partido** de tienda o restaurante (dos o más tramos diarios con pausa intermedia no computable).
   - **Turnos rotatorios y guardias** de cobertura continua como un hospital (turnos de mañana, tarde, noche que cruzan medianoche y guardias de 24 horas con recomendación de descanso post-guardia).
   - **Excepciones** (permisos, cambios de turno, salientes de guardia) y **calendario de festivos por centro de trabajo**.
3. **Consultar cumplimiento horario e incidencias** por persona, día o periodo: presencia actual, horas esperadas frente a trabajadas, desviaciones, retrasos, salidas anticipadas, salidas pendientes, ausencias e historial completo de auditoría.

---

## 2. Dependencias y requisitos técnicos

Todo el sistema requiere únicamente **JDK 17+** y **Maven 3.9+** (o IntelliJ IDEA con Maven embebido), sin dependencias de Node.js ni navegadores externos:

| Componente | Tecnología / Versión | Propósito |
| --- | --- | --- |
| **JDK** | **Java 17+** (probado con OpenJDK 17.0.21 y 27) | Lenguaje y runtime de backend y frontends |
| **Gestor de proyecto** | **Apache Maven 3.9+** (multi-módulo) | Compilación, aislamiento de módulos, ejecución y tests |
| **Servidor HTTP (backend)** | `io.javalin:javalin:6.3.0` | Adaptador de entrada REST |
| **JSON** | `jackson-databind` + `jackson-datatype-jsr310` `2.18.1` | Serialización ISO-8601 del contrato HTTP + JSON |
| **Persistencia relacional** | `org.xerial:sqlite-jdbc:3.47.1.0` | Adaptador de salida SQLite portable sin servidor externo |
| **Logging** | `org.slf4j:slf4j-simple:2.0.16` | Trazas del servidor backend |
| **Interfaz gráfica (3 frontends)** | **Java Swing (`javax.swing`) + `com.formdev:flatlaf:3.5.4`** | Look & Feel moderno en las 3 apps independientes |
| **Cliente HTTP (frontends)** | **`java.net.http.HttpClient`** (estándar Java 17) | Adaptador sustituible `HttpPresenceGateway` |
| **Pruebas automatizadas** | `org.junit.jupiter:junit-jupiter:5.11.3` | Pruebas unitarias, patrones, contrato HTTP y persistencia |

---

## 3. Cómo compilar y ejecutar

### 3.1. Compilar, ejecutar todas las pruebas e instalar módulos locales

Desde la raíz del repositorio `control-presencia/`:

```bash
mvn clean install
```

Para ejecutar únicamente las pruebas sin instalar:

```bash
mvn clean verify
```

### 3.2. Arrancar el backend independiente (Puerto `8080`)

Desde terminal:

```bash
mvn -pl backend exec:java
```

O en **IntelliJ IDEA**: abre `control-presencia/pom.xml` como proyecto Maven y pulsa ▶ *Run* en `backend/.../ApplicationMain.java`.

Al arrancar, el backend:
- Inicializa automáticamente el esquema SQLite en `data/control-presencia.db`.
- Crea el directorio de logs append-only de fichajes en `data/events/YYYY/YYYYMMDD.log`.
- Si la base de datos está vacía (`CONTROL_PRESENCIA_SEED=true`), carga **datos iniciales ficticios** (sin datos personales reales): 3 horarios (Oficina corrido, Restaurante partido, Hospital turnos/guardias), 7 empleados de prueba (incluido `emp-sin-horario` para pruebas de error), festivos, guardias/turnos nocturnos y fichajes de ejemplo.
- Expone el endpoint de salud en `http://localhost:8080/api/health`.

### 3.3. Arrancar el frontend (ventana unificada o 3 aplicaciones independientes)

El proyecto ofrece **dos modos de ejecución** sobre los mismos 3 módulos desacoplados (Java Swing + FlatLaf):

**Opción A — Aplicación unificada con los 3 módulos en una sola ventana (recomendada para demo y uso diario):**

```bash
# Terminal 2 — Ventana unificada con los 3 módulos (Registro, Consulta y Horarios)
mvn -pl frontend-app exec:java
```

O en **IntelliJ IDEA**: pulsa ▶ *Run* en `frontend-app/.../PresenceDesktopMain.java`.

**Opción B — Ejecutar cada módulo frontend en su propia ventana independiente:**

```bash
# Terminal 2 — App 1: Registro de Asistencia (Kiosko de fichaje)
mvn -pl frontend-fichaje exec:java

# Terminal 3 — App 2: Consulta de Presencia, Periodos, Incidencias y Auditoría
mvn -pl frontend-consulta exec:java

# Terminal 4 — App 3: Definición de Horarios, Asignaciones, Guardias y Festivos
mvn -pl frontend-horarios exec:java
```

| Módulo Frontend | Clase Principal | Responsabilidad |
| --- | --- | --- |
| **`frontend-app`** | `PresenceDesktopMain` | Contenedor unificado con menú lateral izquierdo desplegable (3 módulos y sus submódulos en acordeón) y sincronización automática en vivo |
| **`frontend-fichaje`** | `FichajeMain` | Terminal de fichaje (Entrada / Salida), reloj en vivo, selectores visuales de fecha y hora manual, estado actual con regla aplicada e historial de fichajes |
| **`frontend-consulta`** | `ConsultaMain` | Tablero de presencia diaria con KPIs, informe por persona y periodo con exportación CSV/JSON, gestión de incidencias (filtros + Justificar + Resolver) y auditoría |
| **`frontend-horarios`** | `HorariosMain` | Creación, edición (`PUT`) y eliminación (`DELETE`) de horarios (corrido, partido, turnos/guardias) con vistas separadas, empleados/asignaciones, guardias/excepciones y festivos |

### 3.4. Configuración parametrizable (sin rutas absolutas)

Todos los puertos, rutas y URLs admiten parámetros CLI, variables de entorno o propiedades JVM (`-D...`), con valores por defecto relativos y portables:

| Parámetro CLI | Variable de entorno / `-D` | Valor por defecto | Descripción |
| --- | --- | --- | --- |
| `--port=8080` | `CONTROL_PRESENCIA_PORT` / `PORT` | `8080` | Puerto HTTP del backend REST |
| `--db=data/control-presencia.db` | `CONTROL_PRESENCIA_DB` | `data/control-presencia.db` | Ruta relativa del fichero SQLite |
| `--log-dir=data/events` | `CONTROL_PRESENCIA_EVENT_LOG_DIR` | `data/events` | Directorio para logs diarios append-only |
| `--seed=true` | `CONTROL_PRESENCIA_SEED` | `true` | Carga inicial idempotente de datos de prueba |
| `--server=http://localhost:8080` | `CONTROL_PRESENCIA_API_URL` | `http://localhost:8080/api` | URL del backend para cualquier frontend |

Ejemplo arrancando en puerto `9090`:

```bash
mvn -pl backend exec:java -Dexec.args="--port=9090"
mvn -pl frontend-fichaje exec:java -Dexec.args="--server=http://localhost:9090"
```

---

## 4. Estructura del repositorio y módulos Maven

La separación en **7 módulos Maven** garantiza en tiempo de compilación que el dominio es 100 % puro y que ningún frontend puede acceder al backend ni a SQLite:

```text
control-presencia/
├── .github/
│   └── workflows/
│       ├── ci.yml                              # CI: build multi-módulo, tests JUnit 5 y guardia hexagonal
│       └── release.yml                         # CD: publicación automática de GitHub Release en tags v*.*.*
├── pom.xml                                     # POM padre multi-módulo (Java 17)
├── .gitignore
├── README.md
├── docs/
│   └── screenshots/                            # Capturas obligatorias de las 3 apps Swing + incidencias
├── presence-core/                              # Módulo 1: Dominio 100% Java puro (0 dependencias externas)
│   └── src/
│       ├── main/java/software/ulpgc/presence/domain/
│       │   ├── model/                          # Employee, Schedule, TimeSlot, ScheduleAssignment, ShiftException, Holiday, ClockEvent, Incident, DailyAttendanceSummary, PeriodAttendanceReport, AuditEntry
│       │   ├── rule/                           # ScheduleEvaluationRule, ContinuousScheduleRule, SplitScheduleRule, ShiftGuardScheduleRule, ScheduleRuleRegistry
│       │   ├── service/                        # AttendanceCalculator
│       │   └── exception/                      # DomainException, ErrorCode y excepciones específicas
│       └── test/java/software/ulpgc/presence/domain/
│           └── ScheduleRulesDomainTest.java
├── backend/                                    # Módulo 2: Backend Hexagonal (API REST + SQLite + Log diario)
│   └── src/
│       ├── main/java/software/ulpgc/presence/
│       │   ├── application/
│       │   │   ├── port/in/                    # 7 puertos de entrada (casos de uso)
│       │   │   ├── port/out/                   # Repositorios, TrackingEventFileStore y ClockEventObserver
│       │   │   └── service/                    # Servicios de casos de uso, AuditRecorder, AuditingRegisterClockEventDecorator, ClockEventPublisher, FileLogClockEventObserver
│       │   └── infrastructure/
│       │       ├── adapter/in/http/            # PresenceHttpServer, 7 Controllers y DTOs JSON
│       │       ├── adapter/out/persistence/
│       │       │   ├── sqlite/                 # SqliteConnectionProvider, SqliteSchemaInitializer y repositorios SQLite
│       │       │   └── file/                   # DailyLogFileEventStore (ficheros diarios append-only)
│       │       └── config/                     # AppConfig, SampleDataSeeder, PresenceBackendApplication, ApplicationMain
│       └── test/java/software/ulpgc/presence/
│           ├── application/DesignPatternsUnitTest.java
│           └── integration/
│               ├── PersistenceRestartIntegrationTest.java
│               └── HttpApiContractIntegrationTest.java
├── frontend-common/                            # Módulo 3: Puerto sustituible, HttpPresenceGateway, Command y UI Kit FlatLaf
│   └── src/
│       ├── main/java/software/ulpgc/presence/frontend/common/
│       │   ├── port/                           # PresenceGateway, GatewayPayloads, ApiContractException
│       │   ├── adapter/http/                   # HttpPresenceGateway (java.net.http.HttpClient + Jackson)
│       │   ├── command/                        # Command, CommandBus (Patrón Command + SwingWorker)
│       │   ├── config/                         # FrontendConfig (--server=...)
│       │   └── ui/                             # UiTheme, UiFormatters, AppHeaderPanel, FeedbackBanner, BadgeTableCellRenderer, PresenceModuleView, DatePickerField, TimePickerField, DateTimePickerField, TimeCellEditor, ResponsiveTable, WrapLayout
│       └── test/java/software/ulpgc/presence/frontend/common/
│           └── HttpPresenceGatewayTest.java
├── frontend-fichaje/                           # Módulo 4 (App 1): FichajeMain + FichajeFrame (standalone o embebible)
├── frontend-consulta/                          # Módulo 5 (App 2): ConsultaMain + ConsultaFrame (standalone o embebible)
├── frontend-horarios/                          # Módulo 6 (App 3): HorariosMain + HorariosFrame (standalone o embebible)
└── frontend-app/                               # Módulo 7 (App Unificada): PresenceDesktopMain + PresenceDesktopFrame (reúne los 3 módulos)
```

---

## 5. Arquitectura de sistemas

El sistema desacopla completamente presentación, comunicación, lógica de negocio y persistencia. **Ningún frontend depende del módulo `backend` ni de `sqlite-jdbc`**; toda interacción atraviesa el puerto sustituible `PresenceGateway` y su adaptador `HttpPresenceGateway` sobre HTTP + JSON.

```mermaid
flowchart LR
    subgraph Frontends["Aplicaciones Frontend Independientes (Java 17 · Swing + FlatLaf)"]
        F1["App 1: frontend-fichaje<br/>(FichajeMain)"]
        F2["App 2: frontend-consulta<br/>(ConsultaMain)"]
        F3["App 3: frontend-horarios<br/>(HorariosMain)"]
        CMD["Patrón Command<br/>CommandBus + Command"]
        GW["Adaptador Sustituible<br/>PresenceGateway ← HttpPresenceGateway"]
        F1 --> CMD
        F2 --> CMD
        F3 --> CMD
        CMD --> GW
    end

    subgraph Backend["Backend Independiente (Java 17 · localhost:8080)"]
        API["REST API HTTP + JSON<br/>(Javalin Controllers + DTOs)"]
        APP["Casos de Uso + Dominio Puro<br/>(backend + presence-core)"]
        API --> APP
    end

    subgraph Persistence["Persistencia y Trazabilidad"]
        DB[("SQLite<br/>data/control-presencia.db")]
        LOG["Log Diario Append-Only<br/>data/events/YYYY/YYYYMMDD.log"]
    end

    GW -- "HTTP + JSON<br/>(/api/*)" --> API
    APP --> DB
    APP --> LOG
```

---

## 6. Arquitectura interna del backend (Arquitectura Hexagonal)

El backend aplica **Arquitectura Hexagonal (Puertos y Adaptadores)** con flujo estricto de dependencias hacia el interior (verificado automáticamente en GitHub Actions):

- **`presence-core` (`domain`)**: 100 % Java puro sin dependencias de Javalin, Jackson, JDBC ni Swing. Contiene las entidades inmutables (`record`), las excepciones semánticas (`ErrorCode`), el servicio `AttendanceCalculator` y las reglas explícitas de cálculo mediante el patrón *Strategy* (`ScheduleEvaluationRule` + `ScheduleRuleRegistry`).
- **`backend` (`application`)**: Define los **puertos de entrada** (`port/in`, casos de uso) y los **puertos de salida** (`port/out`, contratos de persistencia, auditoría y observadores), junto con los servicios de aplicación, el decorador de auditoría (`AuditingRegisterClockEventDecorator`) y el publicador de eventos (`ClockEventPublisher`).
- **`backend` (`infrastructure`)**:
  - **Adaptadores de entrada (`adapter/in/http`)**: Controladores Javalin (`ClockController`, `AttendanceQueryController`, `ScheduleController`, `EmployeeController`, `IncidentController`, `HolidayController`, `AuditController`), DTOs de entrada y traducción centralizada de `DomainException` a respuestas HTTP estructuradas (`ApiErrorResponse`).
  - **Adaptadores de salida (`adapter/out/persistence`)**: Implementaciones SQLite de todos los repositorios más `DailyLogFileEventStore` para trazabilidad en ficheros diarios inmutables.
  - **Composition Root (`PresenceBackendApplication`)**: Ensambla adaptadores concretos con puertos e inyecta dependencias en tiempo de arranque.

```mermaid
flowchart TB
    subgraph In["Adaptadores de Entrada (backend · infrastructure.adapter.in.http)"]
        HTTP["PresenceHttpServer + Controllers + DTOs"]
    end

    subgraph App["Capa de Aplicación (backend · application)"]
        PIN["Puertos de Entrada (port.in)<br/>RegisterClockEventUseCase · QueryAttendanceUseCase<br/>ManageSchedulesUseCase · ManageIncidentsUseCase<br/>ManageEmployeesUseCase · ManageHolidaysUseCase · QueryAuditLogUseCase"]
        DEC["Decorator de Auditoría (service)<br/>AuditingRegisterClockEventDecorator"]
        SVC["Servicios de Casos de Uso (service)<br/>RegisterClockEventService · QueryAttendanceService<br/>ManageSchedulesService · ManageIncidentsService · AuditRecorder"]
        OBS["Patrón Observer (port.out / service)<br/>ClockEventPublisher → ClockEventObserver<br/>FileLogClockEventObserver"]
        POUT["Puertos de Salida (port.out)<br/>EmployeeRepository · ScheduleRepository · ClockEventRepository<br/>IncidentRepository · HolidayRepository · AuditLogRepository<br/>TrackingEventFileStore"]
    end

    subgraph Dom["Núcleo de Dominio (presence-core · domain — 100% Java puro)"]
        CALC["AttendanceCalculator"]
        RULES["ScheduleRuleRegistry<br/>ContinuousScheduleRule · SplitScheduleRule · ShiftGuardScheduleRule"]
        MODEL["Entidades y Value Objects<br/>Employee · Schedule · TimeSlot · ClockEvent · Incident · Holiday"]
    end

    subgraph Out["Adaptadores de Salida (backend · infrastructure.adapter.out.persistence)"]
        SQL["Repositorios SQLite (sqlite.*)"]
        FILE["DailyLogFileEventStore (file.*)"]
    end

    HTTP --> PIN
    PIN -. decorado por .-> DEC
    DEC --> SVC
    PIN -. implementados por .-> SVC
    SVC --> OBS
    OBS --> POUT
    DEC --> POUT
    SVC --> CALC
    CALC --> RULES
    CALC --> MODEL
    SVC --> POUT
    SQL -. implementan .-> POUT
    FILE -. implementa .-> POUT
```

### 6.1. Aplicación de fundamentos, principios y patrones de Ingeniería del Software II

El diseño refleja explícitamente los 12 temas de teoría de la asignatura:

| Categoría | Concepto aplicado | Ubicación concreta en el proyecto |
| --- | --- | --- |
| **Fundamentos** | Alta cohesión, bajo acoplamiento, modularidad, abstracción y código expresivo | 7 módulos Maven aislados (`presence-core`, `backend`, `frontend-common`, 3 módulos Swing independientes y shell unificado `frontend-app`) |
| **Principios SOLID** | **SRP** (Responsabilidad única) | Reglas separadas por tipo de horario; auditoría y escritura de ficheros extraídas de `RegisterClockEventService` |
| **Principios SOLID** | **OCP** (Abierto/Cerrado) y **Polimorfismo** | `ScheduleEvaluationRule` + `ScheduleRuleRegistry` en dominio; `Command` + `CommandBus` en las vistas Swing |
| **Principios SOLID** | **LSP** (Sustitución de Liskov) | Cualquier implementación de `ScheduleEvaluationRule`, `*Repository`, `ClockEventObserver`, `PresenceGateway` o `RegisterClockEventUseCase` es intercambiable |
| **Principios SOLID** | **ISP** (Segregación de interfaces) | Puertos específicos en `port/in` (7) y `port/out` (10), sin interfaces monolíticas |
| **Principios SOLID** | **DIP** (Inversión de dependencias) e **Inyección de dependencias** | `presence-core`, `application` y las 3 apps Swing dependen solo de abstracciones; ensamblado en `PresenceBackendApplication` y clases `*Main` |
| **Otros principios** | **Composición sobre Herencia (COI)**, **Inmutabilidad**, **Ley de Demeter**, **Diseño por contrato** (mínima sorpresa y mínimo compromiso) | Entidades inmutables `record`, validación de invariantes en constructores, contratos explícitos Java y HTTP+JSON |
| **Patrón creacional** | **Factory Method** | `ScheduleRuleRegistry.withDefaultRules()`, `AppConfig.fromArgsAndEnvironment()`, `FrontendConfig.fromArgsAndEnvironment()` |
| **Patrón estructural** | **Adapter** | Controladores Javalin (`adapter/in/http`), repositorios SQLite (`adapter/out/persistence/sqlite`) y `HttpPresenceGateway` (`java.net.http.HttpClient`) en `frontend-common` |
| **Patrón estructural** | **Decorator** | `AuditingRegisterClockEventDecorator` envuelve `RegisterClockEventUseCase` añadiendo auditoría sin violar SRP |
| **Patrón de comportamiento** | **Command** | `Command` (`void execute()`) + `CommandBus` en `frontend-common` para desacoplar las acciones de usuario de las vistas Swing (Tema 11), además de comandos inmutables en puertos de entrada |
| **Patrón de comportamiento** | **Observer** | `ClockEventPublisher` + `ClockEventObserver` + `FileLogClockEventObserver` (evita referencias circulares aplicando DIP) |
| **Programación funcional** | **Streams e Iterator** | Pipelines `java.util.stream` y streams de primitivos (`mapToLong(...).sum()`) en `AttendanceCalculator`, reglas y frontends |

---

## 7. Modelo de datos y trazabilidad

El esquema relacional en SQLite modela personas, horarios, tramos, asignaciones por periodo, turnos/guardias/excepciones, festivos, fichajes, incidencias y log de auditoría:

```mermaid
erDiagram
    EMPLOYEES ||--o{ SCHEDULE_ASSIGNMENTS : tiene
    SCHEDULES ||--|{ SCHEDULE_SLOTS : define
    SCHEDULES ||--o{ SCHEDULE_ASSIGNMENTS : asignado_en
    EMPLOYEES ||--o{ SHIFT_EXCEPTIONS : recibe
    EMPLOYEES ||--o{ CLOCK_EVENTS : registra
    EMPLOYEES ||--o{ INCIDENTS : genera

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

Además de SQLite, cada fichaje se vuelca de forma **append-only** en `data/events/YYYY/YYYYMMDD.log` (formato TSV con timestamp UTC de grabación, ID de evento, código de empleado, hora del fichaje, tipo `IN`/`OUT`, origen y centro de trabajo), proporcionando doble trazabilidad auditable.

---

## 8. Tipos de horario soportados y ejemplos concretos

Las reglas de cada tipo de horario están encapsuladas en clases independientes (`ScheduleEvaluationRule`) registradas en `ScheduleRuleRegistry`, evitando condicionales dispersos por la aplicación:

### 8.1. Horario corrido (`CONTINUOUS` — `ContinuousScheduleRule`)
- **Ejemplo cargado (`HOR-OFI-01` — Oficina Central)**: Lunes a Viernes, un único tramo `08:00–15:00` (420 min), margen de cortesía `10 min`.
- **Reglas implementadas**:
  - Valida invariante de exactamente 1 tramo dentro del mismo día.
  - Si la primera entrada supera `08:10`, registra `LATE_ARRIVAL` con los minutos exactos de retraso.
  - Si la salida es anterior a `14:55` (tolerancia de 5 min), registra `EARLY_DEPARTURE`.
  - Si queda una entrada abierta pasados 30 min del fin del tramo (`15:30`), marca `PENDING_CLOCK_OUT` e incidencia `MISSING_CLOCK_OUT`.
  - Si no existen fichajes tras `08:10`, marca `ABSENT` e incidencia `ABSENCE`.
  - Si se superan los 420 min esperados en más de 30 min, registra `OVERTIME`.

### 8.2. Horario partido (`SPLIT` — `SplitScheduleRule`)
- **Ejemplo cargado (`HOR-RES-01` — Restaurante Atlántico)**: Todos los días, 2 tramos no solapados: `Servicio mediodía (11:00–15:30)` y `Servicio noche (19:00–23:30)` (540 min totales).
- **Reglas implementadas**:
  - Valida invariante de al menos 2 tramos sin solapamiento.
  - Empareja cada intervalo `IN/OUT` con su tramo correspondiente y **excluye la pausa intermedia (15:30–19:00)** del tiempo trabajado.
  - Evalúa retrasos, salidas anticipadas, salidas pendientes y ausencias **de forma independiente por tramo**.

### 8.3. Turnos rotatorios y guardias (`SHIFT_GUARD` — `ShiftGuardScheduleRule`)
- **Ejemplo cargado (`HOR-HOS-01` — Hospital Insular)**: Cobertura 24/7 con 4 plantillas de tramo:
  - `Turno Mañana`: `08:00–15:00` (420 min)
  - `Turno Tarde`: `15:00–22:00` (420 min)
  - `Turno Noche`: `22:00–08:00 (+1 día)` (`crossesMidnight = true`, 600 min)
  - `Guardia 24h`: `08:00–08:00 (+1 día)` (`crossesMidnight = true`, 1440 min)
- **Reglas implementadas**:
  - Empareja fichajes `IN` del día `D` con su `OUT` correspondiente en la mañana del día `D+1` y evita que ese `OUT` matutino produzca errores al evaluar el día `D+1`.
  - Soporta asignación explícita de `GUARD_DUTY` (guardia), `SHIFT_OVERRIDE` (turno nocturno o cambio puntual), `REST_COMPENSATION` (saliente de guardia) y `JUSTIFIED_LEAVE` (permiso/baja).
  - Cuando un profesional está fichado en una guardia activa, muestra estado `ON_GUARD`; al completar una guardia de `>= 16h`, activa la alerta `postGuardRestRecommended = true`.
  - Permite cobertura en festivos marcando `holidayWorked = true`.

---

## 9. Contrato de comunicación HTTP + JSON

Todas las peticiones y respuestas usan `Content-Type: application/json; charset=UTF-8` (salvo exportación CSV `text/csv`).

### 9.1. Rutas principales

| Método | Ruta | Descripción | Código éxito |
| --- | --- | --- | --- |
| `GET` | `/api/health` | Estado del servicio backend | `200` |
| `GET` | `/api/employees` | Listar empleados | `200` |
| `GET` | `/api/employees/{id}` | Obtener empleado por ID | `200` |
| `POST` | `/api/employees` | Crear empleado de prueba | `201` |
| `POST` | `/api/clock-events` | Registrar fichaje (`IN` / `OUT`) y devolver estado actualizado | `201` |
| `GET` | `/api/clock-events` | Listar fichajes (`?employeeId=&from=&to=` o `?limit=50`) | `200` |
| `GET` | `/api/attendance/current` | Tablero diario de presencia del equipo (`?date=YYYY-MM-DD`) | `200` |
| `GET` | `/api/attendance/daily` | Resumen diario de un empleado (`?employeeId=&date=`) | `200` |
| `GET` | `/api/attendance/period` | Resumen por persona y periodo (`?employeeId=&from=&to=`) | `200` |
| `GET` | `/api/reports/export` | Exportar informe de periodo (`?employeeId=&from=&to=&format=csv\|json`) | `200` |
| `GET` | `/api/schedules` | Listar horarios definidos | `200` |
| `GET` | `/api/schedules/{id}` | Obtener detalle de un horario por ID | `200` |
| `POST` | `/api/schedules` | Crear horario (`CONTINUOUS`, `SPLIT`, `SHIFT_GUARD`) | `201` |
| `PUT` | `/api/schedules/{id}` | Actualizar horario | `200` |
| `DELETE` | `/api/schedules/{id}` | Eliminar horario | `204` |
| `GET` / `POST` | `/api/assignments` | Listar / asignar horario a persona por periodo `[startDate, endDate]` | `200` / `201` |
| `GET` / `POST` / `DELETE` | `/api/shift-exceptions` | Gestionar guardias 24h, turnos puntuales, permisos y salientes | `200` / `201` / `204` |
| `GET` / `POST` / `DELETE` | `/api/holidays` | Gestionar calendario de festivos globales o por centro | `200` / `201` / `204` |
| `GET` | `/api/incidents` | Consultar incidencias filtradas (`?employeeId=&from=&to=&type=&status=`) | `200` |
| `PATCH` | `/api/incidents/{id}/justify` | Justificar incidencia de forma auditable | `200` |
| `PATCH` | `/api/incidents/{id}/resolve` | Marcar incidencia como resuelta | `200` |
| `GET` | `/api/audit-logs` | Consultar historial de auditoría (`?limit=60`) | `200` |

### 9.2. Ejemplos de petición y respuesta

**Registrar fichaje — `POST /api/clock-events`**
```json
{
  "employeeId": "emp-oficina-01",
  "type": "IN",
  "timestamp": "2026-12-09T08:04:00",
  "origin": "KIOSK",
  "notes": "Entrada puntual"
}
```
Respuesta `201 Created`:
```json
{
  "event": {
    "id": "CLK-A1B2C3D4",
    "employeeId": "emp-oficina-01",
    "timestamp": "2026-12-09T08:04:00",
    "type": "IN",
    "origin": "KIOSK",
    "workCenter": "OFICINA_CENTRAL",
    "notes": "Entrada puntual",
    "recordedAt": "2026-12-09T08:04:01Z"
  },
  "dailySummary": {
    "employeeId": "emp-oficina-01",
    "status": "PRESENT",
    "expectedMinutes": 420,
    "workedMinutes": 0,
    "ruleApplied": "ContinuousScheduleRule"
  }
}
```

**Crear o actualizar horario partido — `POST /api/schedules` / `PUT /api/schedules/{id}`**
```json
{
  "code": "HOR-TIENDA-01",
  "name": "Tienda Centro - Partido",
  "description": "Mañana y tarde con pausa intermedia",
  "type": "SPLIT",
  "workCenter": "RESTAURANTE_ATLANTICO",
  "workingDays": ["TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"],
  "slots": [
    { "label": "Mañana", "startTime": "10:00", "endTime": "14:00", "crossesMidnight": false },
    { "label": "Tarde", "startTime": "17:00", "endTime": "21:00", "crossesMidnight": false }
  ],
  "graceMinutes": 10,
  "actor": "admin-horarios"
}
```

### 9.3. Contrato de errores

Todas las excepciones de dominio se devuelven en un formato uniforme que `HttpPresenceGateway` traduce automáticamente a `ApiContractException`:

```json
{
  "timestamp": "2026-12-09T10:15:00Z",
  "status": 409,
  "errorCode": "INCOHERENT_CLOCK_EVENT",
  "message": "No se puede registrar una salida sin tener una entrada abierta previamente.",
  "path": "/api/clock-events"
}
```

| HTTP | `errorCode` | Caso cubierto |
| --- | --- | --- |
| `400` | `INVALID_DATA` | Datos incompletos, fechas/horas malformadas o tramos horarios solapados |
| `404` | `EMPLOYEE_NOT_FOUND` | Persona inexistente al fichar o consultar |
| `404` | `SCHEDULE_NOT_FOUND` / `RESOURCE_NOT_FOUND` | Horario, incidencia, excepción o festivo inexistente |
| `409` | `DUPLICATE_CLOCK_EVENT` | Fichaje duplicado (mismo tipo en ventana de 120s o timestamp idéntico) |
| `409` | `INCOHERENT_CLOCK_EVENT` | Salida sin entrada previa, doble entrada abierta o intervalo incoherente |
| `422` | `SCHEDULE_NOT_ASSIGNED` | Persona sin ningún horario asignado ni guardia/turno puntual |
| `422` | `DATE_OUT_OF_PERIOD` | Fichaje fuera de la vigencia de las asignaciones o rango `from > to` |

---

## 10. Idea propia incorporada y justificación

Se ha incorporado una ampliación cohesionada orientada a la operación real de departamentos de Recursos Humanos y entornos multi-centro:

1. **Flujo de justificación y resolución auditable de incidencias (sin alterar fichajes originales)**:
   - Los fichajes originales permanecen **inmutables** por exigencia legal y de auditoría. Cuando se detecta una incidencia (`LATE_ARRIVAL`, `EARLY_DEPARTURE`, `ABSENCE`, `MISSING_CLOCK_OUT`), un responsable puede **justificarla** (`PATCH /api/incidents/{id}/justify`) o **resolverla** (`PATCH /api/incidents/{id}/resolve`) registrando motivo y responsable.
   - El cambio queda trazado en `audit_log` y actualiza el cumplimiento diario sin borrar ni falsear el fichaje real.
2. **Calendario de festivos por centro de trabajo**:
   - Permite registrar festivos globales (`ALL`) o locales de un centro concreto (`OFICINA_CENTRAL`, `RESTAURANTE_ATLANTICO`, `HOSPITAL_INSULAR`).
   - En oficina evita falsas ausencias evaluando el día como `HOLIDAY` (0h esperadas), mientras que en el hospital, si existe guardia o turno trabajado en festivo, computa `holidayWorked = true` en el informe de periodo.
3. **Exportación reproducible de informes (CSV y JSON)**:
   - Desde la aplicación `frontend-consulta` (`GET /api/reports/export?format=csv|json`), permite guardar en disco el resumen diario y de desviaciones de cualquier empleado y periodo para auditoría externa o nóminas.

---

## 11. Capturas obligatorias

### 11.0. Aplicación unificada con los 3 módulos (`frontend-app` · `PresenceDesktopMain`)
Muestra la ventana principal unificada con **menú lateral izquierdo desplegable en acordeón** (los 3 módulos —*Registro de Asistencia*, *Consulta e Incidencias*, *Horarios y Guardias*— y sus submódulos correspondientes), cabecera minimalista con botón para contraer el menú lateral, indicador de estado en vivo (`● Conectado`) y sincronización automática al cambiar de vista.

![Aplicación unificada con 3 módulos](docs/screenshots/05-aplicacion-unificada.png)

### 11.1. App 1 — Registro de asistencia (`frontend-fichaje` · `FichajeMain`)
Muestra el terminal de fichaje Swing + FlatLaf (reloj digital en tiempo real, selección de persona y origen, modo fecha/hora manual con calendario y selector visual de hora, botones de entrada y salida) y pestaña de estado actual con la regla de dominio aplicada e historial persistido de fichajes.

![Registro de asistencia](docs/screenshots/01-registro-asistencia.png)

### 11.2. App 2 — Consulta de presencia e incidencias (`frontend-consulta` · `ConsultaMain`)
Muestra el tablero diario de presencia con KPIs, filtro por centro de trabajo, visualización de los tres tipos de horario (corrido, partido y turnos/guardias), desviaciones y acceso al informe por periodo.

![Consulta de presencia](docs/screenshots/02-consulta-presencia.png)

Vista de la pestaña **Incidencias y Justificaciones** (idea propia), mostrando filtros por empleado/fechas/tipo/estado e incidencias detectadas automáticamente listas para justificar o resolver con trazabilidad:

![Incidencias y justificaciones](docs/screenshots/04-incidencias-justificacion.png)

### 11.3. App 3 — Definición de horarios, turnos y guardias (`frontend-horarios` · `HorariosMain`)
Muestra la vista de horarios configurados con badges por tipo de horario y acciones dedicadas (**+ Nuevo horario**, **Editar** y **Eliminar**), que abren el formulario de alta/edición con plantillas rápidas (Oficina, Restaurante Partido, Hospital 24h) y editor visual de tramos con soporte de cruce de medianoche.

![Definición de horarios](docs/screenshots/03-definicion-horarios.png)

---

## 12. Verificación realizada

### 12.1. Pruebas automatizadas (`mvn clean verify`)

La suite de **16 pruebas JUnit 5** repartidas en los módulos valida dominio puro, patrones de diseño, persistencia ante reinicio, contrato HTTP y adaptador cliente:

- **`presence-core` — `ScheduleRulesDomainTest` (6 tests)**:
  - Jornada continua puntual (`COMPLETED`, 420/420 min, 0 incidencias).
  - Jornada continua con retraso + salida anticipada (`INCIDENT`, `LATE_ARRIVAL` + `EARLY_DEPARTURE`).
  - Horario partido excluyendo la pausa intermedia y detectando retraso solo en el tramo de noche (`SplitScheduleRule`).
  - Guardia hospitalaria de 24h cruzando medianoche en día festivo (`1445/1440 min`, `guardDuty = true`, `postGuardRestRecommended = true`, `holidayWorked = true`).
  - Festivo en oficina evaluado como `HOLIDAY` sin generar falsa ausencia.
  - Rechazo de invariante al crear un horario partido con tramos solapados (`InvalidDataException`).
- **`backend` — `DesignPatternsUnitTest` (2 tests)**:
  - Verificación del patrón **Observer** (`ClockEventPublisher` notificando múltiples suscriptores desacoplados).
  - Verificación del patrón **Decorator** (`AuditingRegisterClockEventDecorator` registrando auditoría al envolver `RegisterClockEventUseCase`).
- **`backend` — `PersistenceRestartIntegrationTest` (1 test)**:
  - Arranca el backend, crea empleado, horario, asignación y fichajes con retraso; **detiene completamente el backend**, arranca una nueva instancia sobre la misma base de datos SQLite y verifica que todos los horarios, fichajes, incidencias, auditoría y el fichero diario `events/2026/20261116.log` persisten intactos.
- **`backend` — `HttpApiContractIntegrationTest` (4 tests)**:
  - Arranca el servidor HTTP real en puerto efímero y verifica `/api/health`, los 3 horarios cargados, los 6 escenarios de error (`404 EMPLOYEE_NOT_FOUND`, `422 SCHEDULE_NOT_ASSIGNED`, `422 DATE_OUT_OF_PERIOD`, `409 INCOHERENT_CLOCK_EVENT`, `409 DUPLICATE_CLOCK_EVENT`, `400 INVALID_DATA`), el flujo `PATCH /api/incidents/{id}/justify` y `/resolve` con filtro `from`/`to`, la descarga `GET /api/reports/export?format=csv` y el ciclo CRUD completo de horarios (`POST`, `GET /api/schedules/{id}`, `PUT`, `DELETE`).
- **`frontend-common` — `HttpPresenceGatewayTest` (3 tests)**:
  - Verifica con un servidor HTTP embebido la deserialización de `/api/health`, la traducción de respuestas de error HTTP a `ApiContractException`, la normalización de `--server=` en `FrontendConfig` y la ejecución del patrón `Command`.

### 12.2. Comprobación manual reproducible

1. Compilar e instalar módulos: `mvn clean install`.
2. Arrancar el backend: `mvn -pl backend exec:java` (o ▶ `ApplicationMain` en IntelliJ).
3. Arrancar la aplicación unificada (`mvn -pl frontend-app exec:java`, o ▶ `PresenceDesktopMain` en IntelliJ) —o bien cada módulo por separado (`frontend-horarios`, `frontend-fichaje`, `frontend-consulta`)—.
4. En el módulo **Horarios y Guardias**: verificar los 3 horarios cargados (`HOR-OFI-01`, `HOR-RES-01`, `HOR-HOS-01`), pulsar **+ Nuevo horario**, crear un horario, editarlo (**Editar**) y eliminarlo (**Eliminar**).
5. En el módulo **Registro de Asistencia**:
   - Seleccionar un empleado, activar fecha/hora manual con el calendario y selector de hora, pulsar **Fichar Entrada** y **Fichar Salida** y comprobar la actualización inmediata en **Estado actual y últimos fichajes**.
   - Probar errores previsibles en español legible: fichar con `EMP-999` (*Sin horario asignado*), usar una fecha de `2020` en el calendario (*Fecha fuera de periodo*), fichar salida sin entrada previa o fichar entrada dos veces seguidas (*Fichaje duplicado*). El caso `404 EMPLOYEE_NOT_FOUND` queda cubierto además en `HttpApiContractIntegrationTest`.
6. En el módulo **Consulta e Incidencias**:
   - Revisar el tablero de presencia diaria, hacer doble clic en un empleado para inspeccionar su periodo y exportar el informe CSV/JSON.
   - Abrir **Incidencias y Justificaciones**, justificar o resolver una incidencia y verificar el registro en **Trazabilidad y Auditoría**.
7. Detener el backend (`Ctrl+C`) y volver a arrancarlo: la sincronización automática reconecta (`● Conectado`) y confirma que todos los horarios, fichajes, incidencias y auditoría persisten en SQLite.

### 12.3. Flujo de trabajo GitFlow e Integración Continua (GitHub Actions)

El repositorio utiliza **GitFlow** junto con pipelines automatizados en **GitHub Actions**:

- **Ramas permanentes**: `main` (versión estable evaluable, etiquetada `vX.Y.Z`) y `develop` (integración continua).
- **Ramas de soporte**: `feature/*`, `bugfix/*`, `release/*`, `hotfix/*`.
- **Workflows (`.github/workflows/`)**:
  - **`ci.yml` (`CI - Control de Presencia`)**: se ejecuta en `push` (`main`, `develop`, `feature/**`, `bugfix/**`, `release/**`, `hotfix/**`) y `pull_request` hacia `main` y `develop`. Ejecuta:
    1. **`build-and-test`**: `mvn -B clean verify` sobre los 7 módulos Java 17 y publicación de `surefire-reports`.
    2. **`architecture-check`**: verificación automática con `git grep` de todas las fronteras hexagonales (`presence-core` puro, `backend/application` sin infraestructura, `backend` sin Swing, frontends sin SQLite ni acceso al backend) e higiene de repositorio (sin binarios ni `.db`).
  - **`release.yml` (`Release - GitFlow Tag`)**: al publicar un tag `v*.*.*`, ejecuta `mvn -B clean verify` y publica automáticamente la GitHub Release con los `.jar` de todos los módulos y notas generadas.

---

## 13. Límites conocidos

- **Autenticación y roles**: No se ha implementado autenticación JWT ni control de acceso por roles (RBAC); el campo `actor` en las operaciones administrativas se informa de forma declarativa para auditoría. En producción debería acoplarse un adaptador de seguridad OAuth2/OIDC delante de los controladores HTTP.
- **Concurrencia**: SQLite con `busy_timeout = 5000` cubre correctamente un entorno local o de equipo pequeño, pero bajo alta concurrencia de escritura desde múltiples terminales simultáneos convendría sustituir el adaptador de salida por PostgreSQL implementando exactamente los mismos puertos `application.port.out`.
- **Reglas laborales avanzadas**: No se modelan bolsas de horas anuales, cómputo de pluses salariales nocturnos/festivos ni rotaciones cíclicas automáticas (p. ej. patrones 6x4) más allá de la asignación por plantilla y excepciones/guardias puntuales por fecha.
- **Zonas horarias**: El sistema asume una única zona horaria local consistente entre terminales y backend (`LocalDateTime` para la hora oficial del centro de trabajo e `Instant` UTC para la marca auditable `recordedAt`).
