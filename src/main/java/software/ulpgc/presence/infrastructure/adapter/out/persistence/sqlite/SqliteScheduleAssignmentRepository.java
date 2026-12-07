package software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite;

import software.ulpgc.presence.application.port.out.ScheduleAssignmentRepository;
import software.ulpgc.presence.domain.model.ScheduleAssignment;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SqliteScheduleAssignmentRepository implements ScheduleAssignmentRepository {

    private final SqliteConnectionProvider connectionProvider;

    public SqliteScheduleAssignmentRepository(SqliteConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public ScheduleAssignment save(ScheduleAssignment assignment) {
        String sql = """
                INSERT INTO schedule_assignments (id, employee_id, schedule_id, start_date, end_date, notes)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    employee_id = excluded.employee_id,
                    schedule_id = excluded.schedule_id,
                    start_date = excluded.start_date,
                    end_date = excluded.end_date,
                    notes = excluded.notes
                """;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, assignment.id());
            ps.setString(2, assignment.employeeId());
            ps.setString(3, assignment.scheduleId());
            ps.setString(4, assignment.startDate().toString());
            ps.setString(5, assignment.endDate().toString());
            ps.setString(6, assignment.notes());
            ps.executeUpdate();
            return assignment;
        } catch (SQLException e) {
            throw new IllegalStateException("Error guardando asignación de horario: " + assignment.id(), e);
        }
    }

    @Override
    public List<ScheduleAssignment> findByEmployeeId(String employeeId) {
        String sql = "SELECT * FROM schedule_assignments WHERE employee_id = ? ORDER BY start_date DESC";
        List<ScheduleAssignment> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando asignaciones del empleado: " + employeeId, e);
        }
    }

    @Override
    public Optional<ScheduleAssignment> findActiveForEmployeeOnDate(String employeeId, LocalDate date) {
        String sql = """
                SELECT * FROM schedule_assignments
                WHERE employee_id = ? AND start_date <= ? AND end_date >= ?
                ORDER BY start_date DESC
                LIMIT 1
                """;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            String d = date.toString();
            ps.setString(1, employeeId);
            ps.setString(2, d);
            ps.setString(3, d);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando horario activo para empleado " + employeeId, e);
        }
    }

    @Override
    public List<ScheduleAssignment> findAll() {
        String sql = "SELECT * FROM schedule_assignments ORDER BY start_date DESC";
        List<ScheduleAssignment> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Error listando asignaciones de horario.", e);
        }
    }

    private ScheduleAssignment map(ResultSet rs) throws SQLException {
        return new ScheduleAssignment(
                rs.getString("id"),
                rs.getString("employee_id"),
                rs.getString("schedule_id"),
                LocalDate.parse(rs.getString("start_date")),
                LocalDate.parse(rs.getString("end_date")),
                rs.getString("notes")
        );
    }
}
