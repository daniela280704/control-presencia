package software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class SqliteSchemaInitializer {

    private final SqliteConnectionProvider connectionProvider;

    public SqliteSchemaInitializer(SqliteConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    public void initialize() {
        String[] ddlStatements = {
                """
                CREATE TABLE IF NOT EXISTS employees (
                    id TEXT PRIMARY KEY,
                    code TEXT NOT NULL UNIQUE,
                    full_name TEXT NOT NULL,
                    department TEXT NOT NULL DEFAULT '',
                    work_center TEXT NOT NULL,
                    role TEXT NOT NULL DEFAULT '',
                    active INTEGER NOT NULL DEFAULT 1
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS schedules (
                    id TEXT PRIMARY KEY,
                    code TEXT NOT NULL UNIQUE,
                    name TEXT NOT NULL,
                    description TEXT NOT NULL DEFAULT '',
                    type TEXT NOT NULL,
                    work_center TEXT NOT NULL,
                    working_days TEXT NOT NULL,
                    grace_minutes INTEGER NOT NULL DEFAULT 10,
                    active INTEGER NOT NULL DEFAULT 1
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS schedule_slots (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    schedule_id TEXT NOT NULL,
                    slot_order INTEGER NOT NULL,
                    label TEXT NOT NULL,
                    start_time TEXT NOT NULL,
                    end_time TEXT NOT NULL,
                    crosses_midnight INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY (schedule_id) REFERENCES schedules(id) ON DELETE CASCADE
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS schedule_assignments (
                    id TEXT PRIMARY KEY,
                    employee_id TEXT NOT NULL,
                    schedule_id TEXT NOT NULL,
                    start_date TEXT NOT NULL,
                    end_date TEXT NOT NULL,
                    notes TEXT NOT NULL DEFAULT '',
                    FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE,
                    FOREIGN KEY (schedule_id) REFERENCES schedules(id) ON DELETE CASCADE
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS shift_exceptions (
                    id TEXT PRIMARY KEY,
                    employee_id TEXT NOT NULL,
                    date TEXT NOT NULL,
                    type TEXT NOT NULL,
                    slot_label TEXT,
                    slot_start TEXT,
                    slot_end TEXT,
                    crosses_midnight INTEGER NOT NULL DEFAULT 0,
                    reason TEXT NOT NULL DEFAULT '',
                    UNIQUE (employee_id, date),
                    FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS holidays (
                    id TEXT PRIMARY KEY,
                    date TEXT NOT NULL,
                    name TEXT NOT NULL,
                    work_center TEXT NOT NULL DEFAULT 'ALL',
                    UNIQUE (date, work_center)
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS clock_events (
                    id TEXT PRIMARY KEY,
                    employee_id TEXT NOT NULL,
                    timestamp TEXT NOT NULL,
                    event_type TEXT NOT NULL,
                    origin TEXT NOT NULL,
                    work_center TEXT NOT NULL DEFAULT '',
                    notes TEXT NOT NULL DEFAULT '',
                    recorded_at TEXT NOT NULL,
                    FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
                );
                """,
                """
                CREATE INDEX IF NOT EXISTS idx_clock_events_emp_ts
                ON clock_events (employee_id, timestamp);
                """,
                """
                CREATE TABLE IF NOT EXISTS incidents (
                    id TEXT PRIMARY KEY,
                    employee_id TEXT NOT NULL,
                    date TEXT NOT NULL,
                    type TEXT NOT NULL,
                    status TEXT NOT NULL,
                    description TEXT NOT NULL DEFAULT '',
                    deviation_minutes INTEGER NOT NULL DEFAULT 0,
                    justification TEXT NOT NULL DEFAULT '',
                    justified_by TEXT NOT NULL DEFAULT '',
                    justified_at TEXT,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
                );
                """,
                """
                CREATE INDEX IF NOT EXISTS idx_incidents_emp_date
                ON incidents (employee_id, date);
                """,
                """
                CREATE TABLE IF NOT EXISTS audit_log (
                    id TEXT PRIMARY KEY,
                    timestamp TEXT NOT NULL,
                    actor TEXT NOT NULL,
                    action TEXT NOT NULL,
                    entity_type TEXT NOT NULL,
                    entity_id TEXT NOT NULL,
                    details TEXT NOT NULL DEFAULT ''
                );
                """,
                """
                CREATE INDEX IF NOT EXISTS idx_audit_log_ts
                ON audit_log (timestamp DESC);
                """
        };

        try (Connection conn = connectionProvider.getConnection();
             Statement stmt = conn.createStatement()) {
            for (String ddl : ddlStatements) {
                stmt.execute(ddl);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error inicializando el esquema SQLite.", e);
        }
    }
}
