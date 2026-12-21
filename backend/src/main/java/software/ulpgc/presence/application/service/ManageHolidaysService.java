package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.ManageHolidaysUseCase;
import software.ulpgc.presence.application.port.out.AuditLogRepository;
import software.ulpgc.presence.application.port.out.HolidayRepository;
import software.ulpgc.presence.domain.exception.ResourceNotFoundException;
import software.ulpgc.presence.domain.model.Holiday;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class ManageHolidaysService implements ManageHolidaysUseCase {

    private final HolidayRepository holidayRepository;
    private final AuditLogRepository auditLogRepository;

    public ManageHolidaysService(HolidayRepository holidayRepository, AuditLogRepository auditLogRepository) {
        this.holidayRepository = holidayRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    public Holiday createHoliday(LocalDate date, String name, String workCenter, String actor) {
        Holiday holiday = new Holiday(
                "HOL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                date,
                name,
                workCenter
        );
        Holiday saved = holidayRepository.save(holiday);
        AuditRecorder.record(
                auditLogRepository,
                actor,
                "CREATE_HOLIDAY",
                "HOLIDAY",
                saved.id(),
                "Added holiday '" + saved.name() + "' (" + saved.date() + ") for work center " + saved.workCenter()
        );
        return saved;
    }

    @Override
    public List<Holiday> listHolidays() {
        return holidayRepository.findAll();
    }

    @Override
    public void deleteHoliday(String holidayId, String actor) {
        boolean deleted = holidayRepository.deleteById(holidayId);
        if (!deleted) {
            throw new ResourceNotFoundException("No holiday found with ID: " + holidayId);
        }
        AuditRecorder.record(
                auditLogRepository,
                actor,
                "DELETE_HOLIDAY",
                "HOLIDAY",
                holidayId,
                "Deleted holiday " + holidayId
        );
    }
}
