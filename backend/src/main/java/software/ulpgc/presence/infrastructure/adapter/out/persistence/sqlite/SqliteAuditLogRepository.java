package software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite;

import software.ulpgc.presence.application.port.out.AuditLogRepository;
import software.ulpgc.presence.domain.model.AuditEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class SqliteAuditLogRepository implements AuditLogRepository {

    private final SqliteConnectionProvider connectionProvider;

    public SqliteAuditLogRepository(SqliteConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public AuditEntry append(AuditEntry entry) {
        String sql = """
                INSERT INTO audit_log (id, timestamp, actor, action, entity_type, entity_id, details)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, entry.id());
            ps.setString(2, entry.timestamp().toString());
            ps.setString(3, entry.actor());
            ps.setString(4, entry.action());
            ps.setString(5, entry.entityType());
            ps.setString(6, entry.entityId());
            ps.setString(7, entry.details());
            ps.executeUpdate();
            return entry;
        } catch (SQLException e) {
            throw new IllegalStateException("Error escribiendo registro de auditoría.", e);
        }
    }

    @Override
    public List<AuditEntry> findRecent(int limit) {
        String sql = "SELECT * FROM audit_log ORDER BY timestamp DESC LIMIT ?";
        List<AuditEntry> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AuditEntry(
                            rs.getString("id"),
                            Instant.parse(rs.getString("timestamp")),
                            rs.getString("actor"),
                            rs.getString("action"),
                            rs.getString("entity_type"),
                            rs.getString("entity_id"),
                            rs.getString("details")
                    ));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Error leyendo log de auditoría.", e);
        }
    }
}
