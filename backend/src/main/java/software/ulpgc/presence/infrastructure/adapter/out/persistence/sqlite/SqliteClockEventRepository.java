package software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite;

import software.ulpgc.presence.application.port.out.ClockEventRepository;
import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.ClockEventType;
import software.ulpgc.presence.domain.model.ClockOrigin;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SqliteClockEventRepository implements ClockEventRepository {

    private final SqliteConnectionProvider connectionProvider;

    public SqliteClockEventRepository(SqliteConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public ClockEvent save(ClockEvent event) {
        String sql = """
                INSERT INTO clock_events (id, employee_id, timestamp, event_type, origin, work_center, notes, recorded_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, event.id());
            ps.setString(2, event.employeeId());
            ps.setString(3, event.timestamp().toString());
            ps.setString(4, event.type().name());
            ps.setString(5, event.origin().name());
            ps.setString(6, event.workCenter());
            ps.setString(7, event.notes());
            ps.setString(8, event.recordedAt().toString());
            ps.executeUpdate();
            return event;
        } catch (SQLException e) {
            throw new IllegalStateException("Error guardando fichaje: " + event.id(), e);
        }
    }

    @Override
    public List<ClockEvent> findByEmployeeAndDate(String employeeId, LocalDate date) {
        return findByEmployeeAndDateRange(employeeId, date, date);
    }

    @Override
    public List<ClockEvent> findByEmployeeAndDateRange(String employeeId, LocalDate startDate, LocalDate endDate) {
        String sql = """
                SELECT * FROM clock_events
                WHERE employee_id = ? AND substr(timestamp, 1, 10) >= ? AND substr(timestamp, 1, 10) <= ?
                ORDER BY timestamp ASC
                """;
        List<ClockEvent> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            ps.setString(2, startDate.toString());
            ps.setString(3, endDate.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando fichajes del empleado " + employeeId, e);
        }
    }

    @Override
    public List<ClockEvent> findAllRecent(int limit) {
        String sql = "SELECT * FROM clock_events ORDER BY timestamp DESC LIMIT ?";
        List<ClockEvent> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando fichajes recientes.", e);
        }
    }

    private ClockEvent map(ResultSet rs) throws SQLException {
        return new ClockEvent(
                rs.getString("id"),
                rs.getString("employee_id"),
                LocalDateTime.parse(rs.getString("timestamp")),
                ClockEventType.valueOf(rs.getString("event_type")),
                ClockOrigin.valueOf(rs.getString("origin")),
                rs.getString("work_center"),
                rs.getString("notes"),
                Instant.parse(rs.getString("recorded_at"))
        );
    }
}
