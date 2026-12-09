# Control de Presencia

[![CI - Control de Presencia](https://github.com/daniela280704/control-presencia/actions/workflows/ci.yml/badge.svg)](https://github.com/daniela280704/control-presencia/actions/workflows/ci.yml)

**Proyecto extraordinario — Ingeniería del Software II (EII · ULPGC)**  
Sistema completo de control de presencia con **backend Java 17 (Arquitectura Hexagonal)**, persistencia trazable en **SQLite + registro append-only diario** y **tres aplicaciones frontend independientes** comunicadas mediante un contrato explícito **HTTP + JSON**.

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

| Componente | Tecnología / Versión | Propósito |
| --- | --- | --- |
| **JDK** | **Java 17** (probado en OpenJDK 17.0.21) | Lenguaje y runtime del backend |
| **Gestor de proyecto** | **Apache Maven 3.9+** | Compilación, ejecución y tests |
| **Servidor HTTP** | `io.javalin:javalin:6.3.0` | Adaptador de entrada REST + CORS |
| **JSON** | `jackson-databind` + `jackson-datatype-jsr310` `2.18.1` | Serialización ISO-8601 del contrato JSON |
| **Persistencia relacional** | `org.xerial:sqlite-jdbc:3.47.1.0` | Adaptador de salida SQLite portable sin servidor externo |
| **Logging** | `org.slf4j:slf4j-simple:2.0.16` | Trazas del servidor |
| **Pruebas automatizadas** | `org.junit.jupiter:junit-jupiter:5.11.3` | Pruebas unitarias y de integración |
| **Frontends** | **HTML5 + CSS3 + JavaScript (ES Modules)** | 3 apps independientes sin dependencias externas (`npm install` innecesario) |
| **Servidor estático frontend** | **Node.js 18+** (solo módulos estándar `node:http`, `node:fs`) o Python 3 (`http.server`) | Despliegue local independiente en puertos `3001`, `3002`, `3003` |

---

## 3. Cómo compilar y ejecutar

### 3.1. Compilar y ejecutar pruebas automatizadas

Desde la raíz del repositorio `control-presencia/`:

```bash
mvn clean test
```

### 3.2. Arrancar el backend independiente (Puerto `8080`)

```bash
mvn exec:java
```

Al arrancar, el backend:
- Inicializa automáticamente el esquema SQLite en `data/control-presencia.db`.
- Crea el directorio de logs append-only de fichajes en `data/events/YYYY/YYYYMMDD.log`.
- Si la base de datos está vacía (`CONTROL_PRESENCIA_SEED=true`), carga **datos iniciales ficticios** (sin datos personales reales): 3 horarios (Oficina corrido, Restaurante partido, Hospital turnos/guardias), 7 empleados de prueba (incluido `emp-sin-horario` para pruebas de error), festivos, guardias/turnos nocturnos y fichajes de ejemplo.
- Expone el endpoint de salud en `http://localhost:8080/api/health`.

### 3.3. Arrancar las tres aplicaciones frontend independientes

En una segunda terminal, desde la raíz del repositorio:

```bash
# Opción A: Arrancar las 3 aplicaciones a la vez en puertos independientes
node frontends/serve.mjs
```

También puede arrancarse cada aplicación de forma totalmente aislada en procesos independientes:

```bash
# Opción B: Una terminal por cada aplicación frontend
node frontends/serve.mjs fichaje 3001
node frontends/serve.mjs consulta 3002
node frontends/serve.mjs horarios 3003
```

| Aplicación Frontend | URL local | Responsabilidad |
| --- | --- | --- |
| **App 1 · Registro de Asistencia** | `http://localhost:3001` | Kiosko/terminal para fichar entrada/salida, ver estado actual, simular fecha/hora y probar errores de contrato |
| **App 2 · Consulta e Incidencias** | `http://localhost:3002` | Tablero de presencia diaria, resumen por persona y periodo, justificación de incidencias, exportación CSV/JSON y auditoría |
| **App 3 · Definición de Horarios** | `http://localhost:3003` | Creación, edición (`PUT`) y eliminación (`DELETE`) de horarios (corrido, partido, turnos/guardias), asignaciones por periodo, guardias/excepciones y calendario de festivos |

### 3.4. Configuración parametrizable (sin rutas absolutas)

Todas las rutas y puertos se configuran mediante variables de entorno o propiedades JVM (`-D...`), con valores por defecto relativos y portables:

| Variable | Valor por defecto | Descripción |
| --- | --- | --- |
| `CONTROL_PRESENCIA_PORT` (o `PORT`) | `8080` | Puerto HTTP del backend REST |
| `CONTROL_PRESENCIA_DB` | `data/control-presencia.db` | Ruta relativa del fichero SQLite |
| `CONTROL_PRESENCIA_EVENT_LOG_DIR` | `data/events` | Directorio para logs diarios append-only |
| `CONTROL_PRESENCIA_SEED` | `true` | Carga inicial idempotente de datos de demostración |
| Parámetro URL `?api=...` en frontends | `http://localhost:8080/api` | Permite apuntar el adaptador HTTP frontend a otra URL/puerto sin tocar código |

---

## 4. Estructura del repositorio y clases principales

```text
control-presencia/
├── .github/
│   └── workflows/
│       ├── ci.yml                      # CI: arquitectura hexagonal, tests Maven, sintaxis y smoke test frontends
│       └── release.yml                 # CD: publicación automática de GitHub Release en tags v*.*.* (GitFlow)
├── pom.xml
├── .gitignore
├── README.md
├── docs/
│   └── screenshots/                    # Capturas obligatorias de las 3 apps + incidencias
├── frontends/
│   ├── serve.mjs                       # Servidor HTTP estático (0 dependencias externas)
│   ├── shared/
│   │   ├── httpPresenceGateway.js      # Adaptador HTTP+JSON sustituible (contrato cliente)
│   │   ├── uiHelpers.js                # Formateadores y badges compartidos
│   │   └── design-system.css           # Sistema de estilos común
│   ├── frontend-fichaje/               # App 1 (Puerto 3001): Registro de asistencia
│   ├── frontend-consulta/              # App 2 (Puerto 3002): Consulta, incidencias y auditoría
│   └── frontend-horarios/              # App 3 (Puerto 3003): Horarios, guardias y festivos
└── src/
    ├── main/java/software/ulpgc/presence/
    │   ├── domain/
    │   │   ├── model/                  # Employee, Schedule, TimeSlot, ScheduleAssignment, ShiftException, Holiday, ClockEvent, Incident, DailyAttendanceSummary, PeriodAttendanceReport, AuditEntry
    │   │   ├── rule/                   # ScheduleEvaluationRule, ContinuousScheduleRule, SplitScheduleRule, ShiftGuardScheduleRule, ScheduleRuleRegistry
    │   │   ├── service/                # AttendanceCalculator
    │   │   └── exception/              # DomainException, ErrorCode y excepciones específicas
    │   ├── application/
    │   │   ├── port/in/                # RegisterClockEventUseCase, QueryAttendanceUseCase, ManageSchedulesUseCase, ManageEmployeesUseCase, ManageIncidentsUseCase, ManageHolidaysUseCase, QueryAuditLogUseCase
    │   │   ├── port/out/               # Repositorios, TrackingEventFileStore y ClockEventObserver
    │   │   └── service/                # Servicios de casos de uso, AuditRecorder, AuditingRegisterClockEventDecorator, ClockEventPublisher, FileLogClockEventObserver
    │   └── infrastructure/
    │       ├── adapter/in/http/        # PresenceHttpServer, Controllers y DTOs JSON
    │       ├── adapter/out/persistence/
    │       │   ├── sqlite/             # SqliteConnectionProvider, SqliteSchemaInitializer y repositorios SQLite
    │       │   └── file/               # DailyLogFileEventStore (ficheros diarios append-only)
    │       └── config/                 # AppConfig, SampleDataSeeder, PresenceBackendApplication, ApplicationMain
    └── test/java/software/ulpgc/presence/
        ├── application/DesignPatternsUnitTest.java
        ├── domain/ScheduleRulesDomainTest.java
        └── integration/
            ├── PersistenceRestartIntegrationTest.java
            └── HttpApiContractIntegrationTest.java
```

---

## 5. Arquitectura de sistemas

El sistema desacopla completamente presentación, comunicación, lógica de negocio y persistencia. **Ningún frontend escribe ni lee directamente en la base de datos**; toda interacción atraviesa el adaptador sustituible `HttpPresenceGateway` y el contrato HTTP + JSON del backend.

```mermaid
flowchart LR
    subgraph Frontends["Aplicaciones Frontend Independientes"]
        F1["App 1: Registro de Asistencia<br/>(localhost:3001)"]
        F2["App 2: Consulta e Incidencias<br/>(localhost:3002)"]
        F3["App 3: Horarios y Guardias<br/>(localhost:3003)"]
        GW["Adaptador Sustituible<br/>HttpPresenceGateway"]
        F1 --> GW
        F2 --> GW
        F3 --> GW
    end

    subgraph Backend["Backend Independiente (Java 17 · localhost:8080)"]
        API["REST API HTTP + JSON<br/>(Javalin Controllers + DTOs)"]
        APP["Casos de Uso + Dominio<br/>(Arquitectura Hexagonal)"]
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

El backend aplica **Arquitectura Hexagonal (Puertos y Adaptadores)** con flujo estricto de dependencias hacia el interior:

- **`domain`**: 100% Java puro sin dependencias de Javalin, Jackson ni JDBC. Contiene las entidades inmutables (`record`), las excepciones semánticas (`ErrorCode`), el servicio `AttendanceCalculator` y las reglas explícitas de cálculo mediante el patrón *Strategy* (`ScheduleEvaluationRule` + `ScheduleRuleRegistry`).
- **`application`**: Define los **puertos de entrada** (`port/in`, casos de uso) y los **puertos de salida** (`port/out`, contratos de persistencia y auditoría), junto con los servicios de aplicación que orquestan validaciones, registros de auditoría y sincronización de incidencias.
- **`infrastructure`**:
  - **Adaptadores de entrada (`adapter/in/http`)**: Controladores Javalin (`ClockController`, `AttendanceQueryController`, `ScheduleController`, `EmployeeController`, `IncidentController`, `HolidayController`, `AuditController`), DTOs de entrada y traducción centralizada de `DomainException` a respuestas HTTP estructuradas (`ApiErrorResponse`).
  - **Adaptadores de salida (`adapter/out/persistence`)**: Implementaciones SQLite de todos los repositorios más `DailyLogFileEventStore` para trazabilidad en ficheros diarios inmutables.
  - **Composition Root (`PresenceBackendApplication`)**: Ensambla adaptadores concretos con puertos e inyecta dependencias en tiempo de arranque.

```mermaid
flowchart TB
    subgraph In["Adaptadores de Entrada (infrastructure.adapter.in.http)"]
        HTTP["PresenceHttpServer + Controllers + DTOs"]
    end

    subgraph App["Capa de Aplicación (application)"]
        PIN["Puertos de Entrada (port.in)<br/>RegisterClockEventUseCase · QueryAttendanceUseCase<br/>ManageSchedulesUseCase · ManageIncidentsUseCase<br/>ManageEmployeesUseCase · ManageHolidaysUseCase · QueryAuditLogUseCase"]
        DEC["Decorator de Auditoría (service)<br/>AuditingRegisterClockEventDecorator"]
        SVC["Servicios de Casos de Uso (service)<br/>RegisterClockEventService · QueryAttendanceService<br/>ManageSchedulesService · ManageIncidentsService · AuditRecorder"]
        OBS["Patrón Observer (port.out / service)<br/>ClockEventPublisher → ClockEventObserver<br/>FileLogClockEventObserver"]
        POUT["Puertos de Salida (port.out)<br/>EmployeeRepository · ScheduleRepository · ClockEventRepository<br/>IncidentRepository · HolidayRepository · AuditLogRepository<br/>TrackingEventFileStore"]
    end

    subgraph Dom["Núcleo de Dominio (domain — Java puro)"]
        CALC["AttendanceCalculator"]
        RULES["ScheduleRuleRegistry<br/>ContinuousScheduleRule · SplitScheduleRule · ShiftGuardScheduleRule"]
        MODEL["Entidades y Value Objects<br/>Employee · Schedule · TimeSlot · ClockEvent · Incident · Holiday"]
    end

    subgraph Out["Adaptadores de Salida (infrastructure.adapter.out.persistence)"]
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

El diseño refleja explícitamente los conceptos tratados en la asignatura:

| Categoría | Concepto aplicado | Ubicación concreta en el proyecto |
| --- | --- | --- |
| **Fundamentos** | Alta cohesión, bajo acoplamiento, modularidad, abstracción y código expresivo | Separación estricta `domain` / `application` / `infrastructure` y 3 apps frontend aisladas |
| **Principios SOLID** | **SRP** (Responsabilidad única) | Reglas separadas por tipo de horario; `RegisterClockEventService` desacoplado de auditoría y escritura de ficheros |
| **Principios SOLID** | **OCP** (Abierto/Cerrado) y **Polimorfismo** | `ScheduleEvaluationRule` + `ScheduleRuleRegistry`: añadir un nuevo tipo de horario no modifica `AttendanceCalculator` |
| **Principios SOLID** | **LSP** (Sustitución de Liskov) | Cualquier implementación de `ScheduleEvaluationRule`, `*Repository`, `ClockEventObserver` o `RegisterClockEventUseCase` es intercambiable |
| **Principios SOLID** | **ISP** (Segregación de interfaces) | Puertos de entrada y salida específicos por responsabilidad (`port/in`, `port/out`), sin interfaces monolíticas |
| **Principios SOLID** | **DIP** (Inversión de dependencias) e **Inyección de dependencias** | `application` y `domain` dependen solo de interfaces; el ensamblado ocurre exclusivamente en `PresenceBackendApplication` |
| **Otros principios** | **Composición sobre Herencia (COI)**, **Inmutabilidad**, **Ley de Demeter**, **Diseño por contrato** (mínima sorpresa y mínimo compromiso) | Entidades inmutables con `record`, colecciones inmutables, contratos explícitos en puertos Java y API HTTP+JSON |
| **Patrón creacional** | **Factory Method** | `ScheduleRuleRegistry.withDefaultRules()`, `AppConfig.fromEnvironment()` |
| **Patrón estructural** | **Adapter** | Controladores Javalin (`adapter/in/http`), repositorios SQLite (`adapter/out/persistence/sqlite`) y `HttpPresenceGateway` en frontends |
| **Patrón estructural** | **Decorator** | `AuditingRegisterClockEventDecorator` envuelve `RegisterClockEventUseCase` añadiendo auditoría sin violar SRP |
| **Patrón de comportamiento** | **Command** | Objetos de comando inmutables (`RegisterClockCommand`, `SaveScheduleCommand`, `AssignScheduleCommand`, `CreateEmployeeCommand`) |
| **Patrón de comportamiento** | **Observer** | `ClockEventPublisher` + `ClockEventObserver` + `FileLogClockEventObserver` para notificar fichajes sin acoplamiento |
| **Programación funcional** | **Streams e Iterator** | Filtros, emparejamientos y agregaciones funcionales con `java.util.stream` en `AttendanceCalculator` y reglas |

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
  - Evalúa retrasos, salidas anticipadas, salidas pendientes y ausencias **de forma independiente por tramo** (p. ej. completar el mediodía pero faltar al turno de noche genera una incidencia específica en el tramo de noche).

### 8.3. Turnos rotatorios y guardias (`SHIFT_GUARD` — `ShiftGuardScheduleRule`)
- **Ejemplo cargado (`HOR-HOS-01` — Hospital Insular)**: Cobertura 24/7 con 4 plantillas de tramo:
  - `Turno Mañana`: `08:00–15:00` (420 min)
  - `Turno Tarde`: `15:00–22:00` (420 min)
  - `Turno Noche`: `22:00–08:00 (+1 día)` (`crossesMidnight = true`, 600 min)
  - `Guardia 24h`: `08:00–08:00 (+1 día)` (`crossesMidnight = true`, 1440 min)
- **Reglas implementadas**:
  - Empareja fichajes `IN` del día `D` con su `OUT` correspondiente en la mañana del día `D+1` y evita que ese `OUT` matutino produzca errores al evaluar el día `D+1`.
  - Soporta asignación explícita de `GUARD_DUTY` (guardia), `SHIFT_OVERRIDE` (turno nocturno o cambio puntual), `REST_COMPENSATION` (saliente de guardia) y `JUSTIFIED_LEAVE` (permiso/baja).
  - Cuando un profesional está fichado en una guardia activa, muestra estado `ON_GUARD`; al completar una guardia de `>= 16h`, activa la alerta `postGuardRestRecommended = true` (recomendación de descanso compensatorio).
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
  "timestamp": "2026-12-07T08:04:00",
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
    "timestamp": "2026-12-07T08:04:00",
    "type": "IN",
    "origin": "KIOSK",
    "workCenter": "OFICINA_CENTRAL",
    "notes": "Entrada puntual",
    "recordedAt": "2026-12-07T08:04:01Z"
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

**Crear horario partido — `POST /api/schedules`**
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

Todas las excepciones de dominio se devuelven en un formato uniforme:

```json
{
  "timestamp": "2026-12-07T10:15:00Z",
  "status": 409,
  "errorCode": "INCOHERENT_CLOCK_EVENT",
  "message": "Fichaje incoherente: no se puede registrar una SALIDA sin una ENTRADA abierta previa.",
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

1. **Flujo de justificación auditable de incidencias (sin alterar fichajes originales)**:
   - En un sistema real de control de presencia, los fichajes originales deben ser **inmutables** por exigencia legal y de auditoría. Por ello, cuando se detecta una incidencia (`LATE_ARRIVAL`, `EARLY_DEPARTURE`, `ABSENCE`, `MISSING_CLOCK_OUT`), un responsable puede **justificarla** (`PATCH /api/incidents/{id}/justify`) añadiendo el motivo y el actor.
   - La incidencia pasa a `JUSTIFIED`, queda trazada en `audit_log` y actualiza el cumplimiento diario sin borrar ni falsear el fichaje real.
2. **Calendario de festivos por centro de trabajo**:
   - Permite registrar festivos globales (`ALL`) o locales de un centro concreto (`OFICINA_CENTRAL`, `RESTAURANTE_ATLANTICO`, `HOSPITAL_INSULAR`).
   - En oficina evita falsas ausencias evaluando el día como `HOLIDAY` (0h esperadas), mientras que en el hospital, si existe guardia o turno trabajado en festivo, computa `holidayWorked = true` en el informe de periodo.
3. **Exportación reproducible de informes (CSV y JSON)**:
   - Desde la aplicación de consulta (`GET /api/reports/export?format=csv|json`), permite descargar el resumen diario y de desviaciones de cualquier empleado y periodo para auditoría externa o nóminas.

Esta aportación encaja directamente en el dominio sin desviar el objetivo principal porque resuelve tres necesidades reales que aparecen de inmediato al operar horarios de oficina, hostelería y sanidad sobre un mismo sistema.

---

## 11. Capturas obligatorias

### 11.1. Aplicación 1 — Registro de asistencia (`http://localhost:3001`)
Muestra el terminal de fichaje (entrada/salida, selección de origen, modo de fecha/hora simulada, verificador rápido de errores de contrato), el estado en tiempo real con la regla de dominio aplicada y los últimos fichajes persistidos.

![Registro de asistencia](docs/screenshots/01-registro-asistencia.png)

### 11.2. Aplicación 2 — Consulta de presencia e incidencias (`http://localhost:3002`)
Muestra el tablero diario de presencia con KPIs, filtro por centro de trabajo, visualización de los tres tipos de horario (corrido, partido con dos tramos y turnos/descanso post-guardia), desviaciones y acceso al informe por periodo.

![Consulta de presencia](docs/screenshots/02-consulta-presencia.png)

Vista de la pestaña **Incidencias y Justificaciones** (idea propia), mostrando incidencias detectadas automáticamente (retrasos, salidas pendientes, ausencia en tramo nocturno de horario partido) listas para justificar con trazabilidad:

![Incidencias y justificaciones](docs/screenshots/04-incidencias-justificacion.png)

### 11.3. Aplicación 3 — Definición de horarios, turnos y guardias (`http://localhost:3003`)
Muestra el creador interactivo de horarios con plantillas rápidas para Oficina Corrido, Restaurante Partido y Hospital Turnos/Guardias (con soporte `+1d` para cruce de medianoche) y el catálogo configurado.

![Definición de horarios](docs/screenshots/03-definicion-horarios.png)

---

## 12. Verificación realizada

### 12.1. Pruebas automatizadas (`mvn test`)

La suite de **13 pruebas JUnit 5** valida dominio, patrones de diseño, persistencia ante reinicio y contrato HTTP completo:

- **`DesignPatternsUnitTest` (2 tests)**:
  - Verificación del patrón **Observer** (`ClockEventPublisher` notificando múltiples suscriptores desacoplados).
  - Verificación del patrón **Decorator** (`AuditingRegisterClockEventDecorator` registrando auditoría al envolver `RegisterClockEventUseCase`).
- **`ScheduleRulesDomainTest` (6 tests)**:
  - Jornada continua puntual (`COMPLETED`, 420/420 min, 0 incidencias).
  - Jornada continua con retraso + salida anticipada (`INCIDENT`, `LATE_ARRIVAL` + `EARLY_DEPARTURE`).
  - Horario partido excluyendo la pausa intermedia y detectando retraso solo en el tramo de noche (`SplitScheduleRule`).
  - Guardia hospitalaria de 24h cruzando medianoche en día festivo (`1445/1440 min`, `guardDuty = true`, `postGuardRestRecommended = true`, `holidayWorked = true`).
  - Festivo en oficina evaluado como `HOLIDAY` sin generar falsa ausencia.
  - Rechazo de invariante al crear un horario partido con tramos solapados (`InvalidDataException`).
- **`PersistenceRestartIntegrationTest` (1 test)**:
  - Arranca el backend, crea empleado, horario, asignación y fichajes con retraso; **detiene completamente el backend**, arranca una nueva instancia sobre la misma base de datos SQLite y verifica que todos los horarios, fichajes, incidencias, auditoría y el fichero diario `events/2026/20261116.log` persisten intactos.
- **`HttpApiContractIntegrationTest` (4 tests)**:
  - Arranca el servidor HTTP real en puerto efímero y verifica `/api/health`, los 3 horarios cargados, los 6 escenarios de error (`404 EMPLOYEE_NOT_FOUND`, `422 SCHEDULE_NOT_ASSIGNED`, `422 DATE_OUT_OF_PERIOD`, `409 INCOHERENT_CLOCK_EVENT`, `409 DUPLICATE_CLOCK_EVENT`, `400 INVALID_DATA`), el flujo `PATCH /api/incidents/{id}/justify` con filtro `from`/`to`, la descarga `GET /api/reports/export?format=csv` y el ciclo CRUD completo de horarios (`POST`, `GET /api/schedules/{id}`, `PUT`, `DELETE`).

### 12.2. Comprobación manual reproducible

1. Arrancar backend (`mvn exec:java`) y frontends (`node frontends/serve.mjs`).
2. Abrir `http://localhost:3003` y verificar los 3 horarios cargados (`HOR-OFI-01`, `HOR-RES-01`, `HOR-HOS-01`) o crear un nuevo horario usando las plantillas rápidas.
3. Abrir `http://localhost:3001`:
   - Seleccionar `EMP-302 · Enf. Carlos Santana (Demo)`, activar fecha/hora manual, registrar `IN` y `OUT` y verificar actualización inmediata del estado.
   - Probar los botones de verificación de errores (`Persona inexistente (404)`, `Fecha fuera de periodo (422)`), seleccionar `EMP-999` para comprobar `SCHEDULE_NOT_ASSIGNED (422)`, o pulsar dos veces seguidas `Fichar Entrada (IN)` para comprobar `DUPLICATE_CLOCK_EVENT (409)`.
4. Abrir `http://localhost:3002`:
   - Revisar el tablero de presencia diaria y pulsar `Ver periodo` en cualquier persona para inspeccionar el resumen multi-día y descargar el informe CSV.
   - Abrir la pestaña **Incidencias y Justificaciones**, justificar una incidencia abierta y verificar que aparece registrada en **Trazabilidad y Auditoría**.
5. Detener el backend (`Ctrl+C`), volver a ejecutar `mvn exec:java` y recargar las tres aplicaciones para confirmar la persistencia en SQLite.

### 12.3. Flujo de trabajo GitFlow e Integración Continua (GitHub Actions)

El repositorio utiliza **GitFlow** para organizar el ciclo de vida del código junto con pipelines automatizados en **GitHub Actions**:

- **Ramas permanentes**:
  - `main`: versión estable y evaluable lista para entrega/producción (etiquetada con `vX.Y.Z`).
  - `develop`: rama de integración donde convergen las nuevas funcionalidades antes de preparar una release.
- **Ramas de soporte**:
  - `feature/<nombre>`: nuevas funcionalidades (nacen de `develop` y se integran en `develop`).
  - `bugfix/<nombre>`: correcciones sobre `develop`.
  - `release/<versión>`: estabilización y versionado previo a publicar en `main` + tag `v<versión>` y retro-merge a `develop`.
  - `hotfix/<versión>`: correcciones urgentes sobre `main` que se propagan también a `develop`.

```bash
# Ejemplo del ciclo GitFlow en local
git flow feature start mi-funcionalidad
# ... commits ...
git flow feature finish mi-funcionalidad

git flow release start 1.1.0
# ... ajustes de versión / documentación ...
git flow release finish 1.1.0
git push origin main develop --tags
```

- **Workflows de GitHub Actions** (`.github/workflows/`):
  - **`ci.yml` (`CI - Control de Presencia`)**: se ejecuta en cada `push` sobre `main`, `develop`, `feature/**`, `bugfix/**`, `release/**`, `hotfix/**` y en cada `pull_request` hacia `main` o `develop`. Valida:
    1. **Límites de Arquitectura Hexagonal** (sin imports de frameworks en `domain` ni de infraestructura en `application`).
    2. **Compilación y suite JUnit 5** (`mvn -B clean test` + empaquetado JAR + artefacto `surefire-reports`).
    3. **Frontends independientes**: verificación de sintaxis JS con Node 22, aislamiento del adaptador `HttpPresenceGateway` (sin llamadas `fetch()` dispersas) y *smoke test* HTTP 200 en los puertos `3001`, `3002` y `3003`.
  - **`release.yml` (`Release - GitFlow Tag`)**: se dispara automáticamente al publicar un tag `v*.*.*` desde un cierre de `release/*` o `hotfix/*`, verifica el proyecto con `mvn -B clean verify` y crea una **GitHub Release** con el `.jar` compilado y notas generadas automáticamente.

---

## 13. Límites conocidos

- **Autenticación y roles**: No se ha implementado autenticación JWT ni control de acceso por roles (RBAC); el campo `actor` en las operaciones administrativas se informa de forma declarativa para auditoría. En producción debería acoplarse un adaptador de seguridad OAuth2/OIDC delante de los controladores HTTP.
- **Concurrencia**: SQLite con `busy_timeout = 5000` cubre correctamente un entorno local o de equipo pequeño, pero bajo alta concurrencia de escritura desde múltiples terminales simultáneos convendría sustituir el adaptador de salida por PostgreSQL implementando exactamente los mismos puertos `application.port.out`.
- **Reglas laborales avanzadas**: No se modelan bolsas de horas anuales, cómputo de pluses salariales nocturnos/festivos ni rotaciones cíclicas automáticas (p. ej. patrones 6x4) más allá de la asignación por plantilla y excepciones/guardias puntuales por fecha.
- **Zonas horarias**: El sistema asume una única zona horaria local consistente entre terminales y backend (`LocalDateTime` para la hora oficial del centro de trabajo e `Instant` UTC para la marca auditable `recordedAt`).
