package software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite;

import software.ulpgc.presence.application.port.out.IncidentRepository;
import software.ulpgc.presence.domain.model.Incident;
import software.ulpgc.presence.domain.model.IncidentStatus;
import software.ulpgc.presence.domain.model.IncidentType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SqliteIncidentRepository implements IncidentRepository {

    private final SqliteConnectionProvider connectionProvider;

    public SqliteIncidentRepository(SqliteConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Incident save(Incident incident) {
        String sql = """
                INSERT INTO incidents (id, employee_id, date, type, status, description, deviation_minutes,
                                       justification, justified_by, justified_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    status = excluded.status,
                    description = excluded.description,
                    deviation_minutes = excluded.deviation_minutes,
                    justification = excluded.justification,
                    justified_by = excluded.justified_by,
                    justified_at = excluded.justified_at
                """;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, incident.id());
            ps.setString(2, incident.employeeId());
            ps.setString(3, incident.date().toString());
            ps.setString(4, incident.type().name());
            ps.setString(5, incident.status().name());
            ps.setString(6, incident.description());
            ps.setLong(7, incident.deviationMinutes());
            ps.setString(8, incident.justification());
            ps.setString(9, incident.justifiedBy());
            ps.setString(10, incident.justifiedAt() != null ? incident.justifiedAt().toString() : null);
            ps.setString(11, incident.createdAt().toString());
            ps.executeUpdate();
            return incident;
        } catch (SQLException e) {
            throw new IllegalStateException("Error guardando incidencia: " + incident.id(), e);
        }
    }

    @Override
    public Optional<Incident> findById(String id) {
        String sql = "SELECT * FROM incidents WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando incidencia: " + id, e);
        }
    }

    @Override
    public List<Incident> findByEmployeeAndDate(String employeeId, LocalDate date) {
        return findFiltered(employeeId, date, date, null, null);
    }

    @Override
    public List<Incident> findFiltered(
            String employeeId,
            LocalDate startDate,
            LocalDate endDate,
            IncidentType type,
            IncidentStatus status
    ) {
        StringBuilder sql = new StringBuilder("SELECT * FROM incidents WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (employeeId != null && !employeeId.isBlank()) {
            sql.append(" AND employee_id = ?");
            params.add(employeeId);
        }
        if (startDate != null) {
            sql.append(" AND date >= ?");
            params.add(startDate.toString());
        }
        if (endDate != null) {
            sql.append(" AND date <= ?");
            params.add(endDate.toString());
        }
        if (type != null) {
            sql.append(" AND type = ?");
            params.add(type.name());
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY date DESC, created_at DESC");

        List<Incident> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando incidencias filtradas.", e);
        }
    }

    @Override
    public void deleteOpenByEmployeeDateAndType(String employeeId, LocalDate date, IncidentType type) {
        String sql = "DELETE FROM incidents WHERE employee_id = ? AND date = ? AND type = ? AND status = 'OPEN'";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            ps.setString(2, date.toString());
            ps.setString(3, type.name());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Error limpiando incidencias resueltas automáticamente.", e);
        }
    }

    private Incident map(ResultSet rs) throws SQLException {
        String justifiedAt = rs.getString("justified_at");
        return new Incident(
                rs.getString("id"),
                rs.getString("employee_id"),
                LocalDate.parse(rs.getString("date")),
                IncidentType.valueOf(rs.getString("type")),
                IncidentStatus.valueOf(rs.getString("status")),
                rs.getString("description"),
                rs.getLong("deviation_minutes"),
                rs.getString("justification"),
                rs.getString("justified_by"),
                justifiedAt != null && !justifiedAt.isBlank() ? Instant.parse(justifiedAt) : null,
                Instant.parse(rs.getString("created_at"))
        );
    }
}
