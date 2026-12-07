package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.QueryAuditLogUseCase;
import software.ulpgc.presence.application.port.out.AuditLogRepository;
import software.ulpgc.presence.domain.model.AuditEntry;

import java.util.List;

public class QueryAuditLogService implements QueryAuditLogUseCase {

    private final AuditLogRepository auditLogRepository;

    public QueryAuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    public List<AuditEntry> getRecentEntries(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 250));
        return auditLogRepository.findRecent(safeLimit);
    }
}
