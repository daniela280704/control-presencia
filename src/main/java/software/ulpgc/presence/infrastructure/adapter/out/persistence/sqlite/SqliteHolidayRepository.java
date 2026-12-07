package software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite;

import software.ulpgc.presence.application.port.out.HolidayRepository;
import software.ulpgc.presence.domain.model.Holiday;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SqliteHolidayRepository implements HolidayRepository {

    private final SqliteConnectionProvider connectionProvider;

    public SqliteHolidayRepository(SqliteConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Holiday save(Holiday holiday) {
        String sql = """
                INSERT INTO holidays (id, date, name, work_center)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(date, work_center) DO UPDATE SET
                    name = excluded.name
                """;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, holiday.id());
            ps.setString(2, holiday.date().toString());
            ps.setString(3, holiday.name());
            ps.setString(4, holiday.workCenter());
            ps.executeUpdate();
            return holiday;
        } catch (SQLException e) {
            throw new IllegalStateException("Error guardando festivo: " + holiday.date(), e);
        }
    }

    @Override
    public Optional<Holiday> findForDateAndWorkCenter(LocalDate date, String workCenter) {
        String sql = """
                SELECT * FROM holidays
                WHERE date = ? AND (UPPER(work_center) = UPPER(?) OR UPPER(work_center) = 'ALL')
                ORDER BY CASE WHEN UPPER(work_center) = 'ALL' THEN 1 ELSE 0 END ASC
                LIMIT 1
                """;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, date.toString());
            ps.setString(2, workCenter != null ? workCenter : Holiday.ALL_CENTERS);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando festivo para fecha: " + date, e);
        }
    }

    @Override
    public List<Holiday> findAll() {
        String sql = "SELECT * FROM holidays ORDER BY date ASC";
        List<Holiday> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Error listando festivos.", e);
        }
    }

    @Override
    public boolean deleteById(String id) {
        String sql = "DELETE FROM holidays WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Error eliminando festivo: " + id, e);
        }
    }

    private Holiday map(ResultSet rs) throws SQLException {
        return new Holiday(
                rs.getString("id"),
                LocalDate.parse(rs.getString("date")),
                rs.getString("name"),
                rs.getString("work_center")
        );
    }
}
