package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.ManageSchedulesUseCase;
import software.ulpgc.presence.application.port.out.*;
import software.ulpgc.presence.domain.exception.EmployeeNotFoundException;
import software.ulpgc.presence.domain.exception.InvalidDataException;
import software.ulpgc.presence.domain.exception.ResourceNotFoundException;
import software.ulpgc.presence.domain.exception.ScheduleNotFoundException;
import software.ulpgc.presence.domain.model.Schedule;
import software.ulpgc.presence.domain.model.ScheduleAssignment;
import software.ulpgc.presence.domain.model.ShiftException;

import java.util.List;
import java.util.UUID;

public class ManageSchedulesService implements ManageSchedulesUseCase {

    private final ScheduleRepository scheduleRepository;
    private final ScheduleAssignmentRepository assignmentRepository;
    private final ShiftExceptionRepository shiftExceptionRepository;
    private final EmployeeRepository employeeRepository;
    private final AuditLogRepository auditLogRepository;

    public ManageSchedulesService(
            ScheduleRepository scheduleRepository,
            ScheduleAssignmentRepository assignmentRepository,
            ShiftExceptionRepository shiftExceptionRepository,
            EmployeeRepository employeeRepository,
            AuditLogRepository auditLogRepository
    ) {
        this.scheduleRepository = scheduleRepository;
        this.assignmentRepository = assignmentRepository;
        this.shiftExceptionRepository = shiftExceptionRepository;
        this.employeeRepository = employeeRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    public Schedule createSchedule(SaveScheduleCommand command) {
        if (command == null) {
            throw new InvalidDataException("Los datos del horario son obligatorios.");
        }
        String id = "SCH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Schedule schedule = new Schedule(
                id,
                command.code(),
                command.name(),
                command.description(),
                command.type(),
                command.workCenter(),
                command.workingDays(),
                command.slots(),
                command.graceMinutes(),
                true
        );
        Schedule saved = scheduleRepository.save(schedule);
        AuditRecorder.record(
                auditLogRepository,
                command.actor(),
                "CREATE_SCHEDULE",
                "SCHEDULE",
                saved.id(),
                "Creado horario '" + saved.name() + "' (" + saved.type() + ") para " + saved.workCenter()
        );
        return saved;
    }

    @Override
    public Schedule updateSchedule(String scheduleId, SaveScheduleCommand command) {
        Schedule existing = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ScheduleNotFoundException(scheduleId));
        if (command == null) {
            throw new InvalidDataException("Los datos de actualización del horario son obligatorios.");
        }
        Schedule updated = new Schedule(
                existing.id(),
                command.code() != null && !command.code().isBlank() ? command.code() : existing.code(),
                command.name(),
                command.description(),
                command.type(),
                command.workCenter(),
                command.workingDays(),
                command.slots(),
                command.graceMinutes(),
                existing.active()
        );
        Schedule saved = scheduleRepository.save(updated);
        AuditRecorder.record(
                auditLogRepository,
                command.actor(),
                "UPDATE_SCHEDULE",
                "SCHEDULE",
                saved.id(),
                "Modificado horario '" + saved.name() + "' (" + saved.type() + ")"
        );
        return saved;
    }

    @Override
    public void deleteSchedule(String scheduleId, String actor) {
        Schedule existing = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ScheduleNotFoundException(scheduleId));
        scheduleRepository.deleteById(scheduleId);
        AuditRecorder.record(
                auditLogRepository,
                actor,
                "DELETE_SCHEDULE",
                "SCHEDULE",
                scheduleId,
                "Eliminado horario '" + existing.name() + "'"
        );
    }

    @Override
    public List<Schedule> listSchedules() {
        return scheduleRepository.findAll();
    }

    @Override
    public Schedule getSchedule(String scheduleId) {
        return scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ScheduleNotFoundException(scheduleId));
    }

    @Override
    public ScheduleAssignment assignSchedule(AssignScheduleCommand command) {
        if (command == null) {
            throw new InvalidDataException("Los datos de asignación son obligatorios.");
        }
        var employee = employeeRepository.findById(command.employeeId())
                .orElseThrow(() -> new EmployeeNotFoundException(command.employeeId()));
        var schedule = scheduleRepository.findById(command.scheduleId())
                .orElseThrow(() -> new ScheduleNotFoundException(command.scheduleId()));

        ScheduleAssignment assignment = new ScheduleAssignment(
                "ASN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                employee.id(),
                schedule.id(),
                command.startDate(),
                command.endDate(),
                command.notes()
        );
        ScheduleAssignment saved = assignmentRepository.save(assignment);
        AuditRecorder.record(
                auditLogRepository,
                command.actor(),
                "ASSIGN_SCHEDULE",
                "SCHEDULE_ASSIGNMENT",
                saved.id(),
                "Asignado horario '" + schedule.name() + "' a " + employee.fullName()
                        + " (" + saved.startDate() + " a " + saved.endDate() + ")"
        );
        return saved;
    }

    @Override
    public List<ScheduleAssignment> listAssignments(String employeeId) {
        if (employeeId != null && !employeeId.isBlank()) {
            return assignmentRepository.findByEmployeeId(employeeId);
        }
        return assignmentRepository.findAll();
    }

    @Override
    public ShiftException registerShiftException(RegisterShiftExceptionCommand command) {
        if (command == null) {
            throw new InvalidDataException("Los datos de turno/guardia/excepción son obligatorios.");
        }
        var employee = employeeRepository.findById(command.employeeId())
                .orElseThrow(() -> new EmployeeNotFoundException(command.employeeId()));

        ShiftException exception = new ShiftException(
                "EXC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                employee.id(),
                command.date(),
                command.type(),
                command.customSlot(),
                command.reason()
        );
        ShiftException saved = shiftExceptionRepository.save(exception);
        AuditRecorder.record(
                auditLogRepository,
                command.actor(),
                "REGISTER_" + saved.type().name(),
                "SHIFT_EXCEPTION",
                saved.id(),
                "Registrado " + saved.type() + " para " + employee.fullName()
                        + " el " + saved.date() + ": " + saved.reason()
        );
        return saved;
    }

    @Override
    public List<ShiftException> listShiftExceptions(String employeeId) {
        if (employeeId != null && !employeeId.isBlank()) {
            return shiftExceptionRepository.findAll().stream()
                    .filter(e -> e.employeeId().equals(employeeId))
                    .toList();
        }
        return shiftExceptionRepository.findAll();
    }

    @Override
    public void deleteShiftException(String exceptionId, String actor) {
        boolean deleted = shiftExceptionRepository.deleteById(exceptionId);
        if (!deleted) {
            throw new ResourceNotFoundException("No existe ninguna excepción/guardia con identificador: " + exceptionId);
        }
        AuditRecorder.record(
                auditLogRepository,
                actor,
                "DELETE_SHIFT_EXCEPTION",
                "SHIFT_EXCEPTION",
                exceptionId,
                "Eliminada excepción/guardia " + exceptionId
        );
    }
}
