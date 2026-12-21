package software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite;

import software.ulpgc.presence.application.port.out.ShiftExceptionRepository;
import software.ulpgc.presence.domain.model.ShiftException;
import software.ulpgc.presence.domain.model.ShiftExceptionType;
import software.ulpgc.presence.domain.model.TimeSlot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SqliteShiftExceptionRepository implements ShiftExceptionRepository {

    private final SqliteConnectionProvider connectionProvider;

    public SqliteShiftExceptionRepository(SqliteConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public ShiftException save(ShiftException exception) {
        String sql = """
                INSERT INTO shift_exceptions (id, employee_id, date, type, slot_label, slot_start, slot_end, crosses_midnight, reason)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(employee_id, date) DO UPDATE SET
                    type = excluded.type,
                    slot_label = excluded.slot_label,
                    slot_start = excluded.slot_start,
                    slot_end = excluded.slot_end,
                    crosses_midnight = excluded.crosses_midnight,
                    reason = excluded.reason
                """;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, exception.id());
            ps.setString(2, exception.employeeId());
            ps.setString(3, exception.date().toString());
            ps.setString(4, exception.type().name());
            if (exception.customSlot() != null) {
                ps.setString(5, exception.customSlot().label());
                ps.setString(6, exception.customSlot().startTime().toString());
                ps.setString(7, exception.customSlot().endTime().toString());
                ps.setInt(8, exception.customSlot().crossesMidnight() ? 1 : 0);
            } else {
                ps.setString(5, null);
                ps.setString(6, null);
                ps.setString(7, null);
                ps.setInt(8, 0);
            }
            ps.setString(9, exception.reason());
            ps.executeUpdate();
            return findByEmployeeAndDate(exception.employeeId(), exception.date()).orElse(exception);
        } catch (SQLException e) {
            throw new IllegalStateException("Error saving shift exception or guard duty: " + exception.id(), e);
        }
    }

    @Override
    public Optional<ShiftException> findByEmployeeAndDate(String employeeId, LocalDate date) {
        String sql = "SELECT * FROM shift_exceptions WHERE employee_id = ? AND date = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            ps.setString(2, date.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error querying shift exception for employee " + employeeId, e);
        }
    }

    @Override
    public List<ShiftException> findByEmployeeAndPeriod(String employeeId, LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT * FROM shift_exceptions WHERE employee_id = ? AND date >= ? AND date <= ? ORDER BY date ASC";
        List<ShiftException> list = new ArrayList<>();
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
            throw new IllegalStateException("Error querying shift exceptions for period.", e);
        }
    }

    @Override
    public List<ShiftException> findAll() {
        String sql = "SELECT * FROM shift_exceptions ORDER BY date DESC";
        List<ShiftException> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Error listing shift exceptions and guard duties.", e);
        }
    }

    @Override
    public boolean deleteById(String id) {
        String sql = "DELETE FROM shift_exceptions WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Error deleting shift exception: " + id, e);
        }
    }

    private ShiftException map(ResultSet rs) throws SQLException {
        TimeSlot slot = null;
        String label = rs.getString("slot_label");
        if (label != null && !label.isBlank()) {
            slot = new TimeSlot(
                    label,
                    LocalTime.parse(rs.getString("slot_start")),
                    LocalTime.parse(rs.getString("slot_end")),
                    rs.getInt("crosses_midnight") == 1
            );
        }
        return new ShiftException(
                rs.getString("id"),
                rs.getString("employee_id"),
                LocalDate.parse(rs.getString("date")),
                ShiftExceptionType.valueOf(rs.getString("type")),
                slot,
                rs.getString("reason")
        );
    }
}
