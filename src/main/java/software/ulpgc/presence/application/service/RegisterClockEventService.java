package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.RegisterClockEventUseCase;
import software.ulpgc.presence.application.port.out.*;
import software.ulpgc.presence.domain.exception.*;
import software.ulpgc.presence.domain.model.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class RegisterClockEventService implements RegisterClockEventUseCase {

    private static final long DUPLICATE_WINDOW_SECONDS = 120;

    private final EmployeeRepository employeeRepository;
    private final ScheduleAssignmentRepository assignmentRepository;
    private final ShiftExceptionRepository shiftExceptionRepository;
    private final ClockEventRepository clockEventRepository;
    private final AuditLogRepository auditLogRepository;
    private final TrackingEventFileStore fileEventStore;
    private final QueryAttendanceService queryAttendanceService;

    public RegisterClockEventService(
            EmployeeRepository employeeRepository,
            ScheduleAssignmentRepository assignmentRepository,
            ShiftExceptionRepository shiftExceptionRepository,
            ClockEventRepository clockEventRepository,
            AuditLogRepository auditLogRepository,
            TrackingEventFileStore fileEventStore,
            QueryAttendanceService queryAttendanceService
    ) {
        this.employeeRepository = employeeRepository;
        this.assignmentRepository = assignmentRepository;
        this.shiftExceptionRepository = shiftExceptionRepository;
        this.clockEventRepository = clockEventRepository;
        this.auditLogRepository = auditLogRepository;
        this.fileEventStore = fileEventStore;
        this.queryAttendanceService = queryAttendanceService;
    }

    @Override
    public ClockEventRegistrationResult register(RegisterClockCommand command) {
        if (command == null) {
            throw new InvalidDataException("El cuerpo de la petición de fichaje es obligatorio.");
        }
        if (command.employeeId() == null || command.employeeId().isBlank()) {
            throw new InvalidDataException("El identificador de empleado es obligatorio para fichar.");
        }
        if (command.type() == null) {
            throw new InvalidDataException("El tipo de evento (IN o OUT) es obligatorio.");
        }

        Employee employee = employeeRepository.findById(command.employeeId())
                .orElseThrow(() -> new EmployeeNotFoundException(command.employeeId()));

        LocalDateTime eventTime = command.timestamp() != null ? command.timestamp() : LocalDateTime.now().withNano(0);
        LocalDate eventDate = eventTime.toLocalDate();

        validateScheduleCoverage(employee.id(), eventDate, command.type());

        List<ClockEvent> windowEvents = new ArrayList<>();
        windowEvents.addAll(clockEventRepository.findByEmployeeAndDate(employee.id(), eventDate.minusDays(1)));
        windowEvents.addAll(clockEventRepository.findByEmployeeAndDate(employee.id(), eventDate));
        windowEvents.sort(Comparator.comparing(ClockEvent::timestamp));

        validateNoDuplicateOrIncoherence(windowEvents, eventTime, command.type());

        ClockEvent event = new ClockEvent(
                "CLK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                employee.id(),
                eventTime,
                command.type(),
                command.origin() != null ? command.origin() : ClockOrigin.WEB,
                employee.workCenter(),
                command.notes(),
                Instant.now()
        );

        ClockEvent saved = clockEventRepository.save(event);
        if (fileEventStore != null) {
            fileEventStore.append(saved, employee.code());
        }

        AuditRecorder.record(
                auditLogRepository,
                employee.code(),
                "CLOCK_" + saved.type().name(),
                "CLOCK_EVENT",
                saved.id(),
                "Fichaje " + saved.type() + " de " + employee.fullName()
                        + " a las " + saved.timestamp() + " desde " + saved.origin()
        );

        // If this OUT closes an overnight IN from the previous day, evaluate the shift start day too
        LocalDate summaryDate = resolveSummaryDate(windowEvents, saved);
        LocalDateTime evalTime = eventTime.plusSeconds(1);
        DailyAttendanceSummary summary = queryAttendanceService.evaluateAndSyncIncidents(employee, summaryDate, evalTime);

        return new ClockEventRegistrationResult(saved, summary);
    }

    private void validateScheduleCoverage(String employeeId, LocalDate eventDate, ClockEventType eventType) {
        boolean hasExceptionToday = shiftExceptionRepository.findByEmployeeAndDate(employeeId, eventDate).isPresent();
        if (hasExceptionToday) {
            return;
        }
        boolean hasActiveToday = assignmentRepository.findActiveForEmployeeOnDate(employeeId, eventDate).isPresent();
        if (hasActiveToday) {
            return;
        }
        // Allow an early OUT closing an overnight shift from yesterday
        if (eventType == ClockEventType.OUT) {
            boolean hasYesterdayCoverage =
                    assignmentRepository.findActiveForEmployeeOnDate(employeeId, eventDate.minusDays(1)).isPresent()
                            || shiftExceptionRepository.findByEmployeeAndDate(employeeId, eventDate.minusDays(1)).isPresent();
            if (hasYesterdayCoverage) {
                return;
            }
        }

        List<ScheduleAssignment> allAssignments = assignmentRepository.findByEmployeeId(employeeId);
        if (allAssignments.isEmpty()) {
            throw new ScheduleNotAssignedException(employeeId, eventDate);
        }
        throw new DateOutOfPeriodException(
                "La fecha del fichaje (" + eventDate + ") está fuera del periodo de vigencia de los horarios asignados al empleado " + employeeId + ".");
    }

    private void validateNoDuplicateOrIncoherence(
            List<ClockEvent> windowEvents,
            LocalDateTime eventTime,
            ClockEventType newType
    ) {
        for (ClockEvent existing : windowEvents) {
            long secondsDiff = Math.abs(Duration.between(existing.timestamp(), eventTime).toSeconds());
            if (existing.type() == newType && secondsDiff <= DUPLICATE_WINDOW_SECONDS) {
                throw new DuplicateClockEventException(
                        "Fichaje duplicado: ya existe un evento " + newType + " a las " + existing.timestamp()
                                + " (diferencia de " + secondsDiff + "s).");
            }
            if (secondsDiff == 0) {
                throw new DuplicateClockEventException(
                        "Fichaje duplicado: ya existe un registro exactamente en " + eventTime + ".");
            }
        }

        List<ClockEvent> beforeOrAt = windowEvents.stream()
                .filter(e -> !e.timestamp().isAfter(eventTime))
                .sorted(Comparator.comparing(ClockEvent::timestamp))
                .toList();

        ClockEvent lastPrior = beforeOrAt.isEmpty() ? null : beforeOrAt.get(beforeOrAt.size() - 1);

        if (newType == ClockEventType.OUT) {
            if (lastPrior == null || lastPrior.type() != ClockEventType.IN) {
                throw new IncoherentClockEventException(
                        "Fichaje incoherente: no se puede registrar una SALIDA sin una ENTRADA abierta previa.");
            }
            long hoursSinceIn = Duration.between(lastPrior.timestamp(), eventTime).toHours();
            if (hoursSinceIn > 28) {
                throw new IncoherentClockEventException(
                        "Fichaje incoherente: la entrada abierta más reciente (" + lastPrior.timestamp()
                                + ") supera el límite máximo de 28 horas.");
            }
        } else {
            if (lastPrior != null && lastPrior.type() == ClockEventType.IN) {
                boolean sameDay = lastPrior.timestamp().toLocalDate().equals(eventTime.toLocalDate());
                long hoursSinceIn = Duration.between(lastPrior.timestamp(), eventTime).toHours();
                if (sameDay || hoursSinceIn < 20) {
                    throw new IncoherentClockEventException(
                            "Fichaje incoherente: el empleado ya tiene una ENTRADA abierta a las "
                                    + lastPrior.timestamp() + " pendiente de salida.");
                }
            }
        }
    }

    private LocalDate resolveSummaryDate(List<ClockEvent> priorEvents, ClockEvent saved) {
        if (saved.type() == ClockEventType.OUT) {
            ClockEvent lastPrior = priorEvents.stream()
                    .filter(e -> !e.timestamp().isAfter(saved.timestamp()))
                    .max(Comparator.comparing(ClockEvent::timestamp))
                    .orElse(null);
            if (lastPrior != null
                    && lastPrior.type() == ClockEventType.IN
                    && !lastPrior.timestamp().toLocalDate().equals(saved.timestamp().toLocalDate())) {
                return lastPrior.timestamp().toLocalDate();
            }
        }
        return saved.timestamp().toLocalDate();
    }
}
