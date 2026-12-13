package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.RegisterClockEventUseCase;
import software.ulpgc.presence.application.port.out.*;
import software.ulpgc.presence.domain.exception.*;
import software.ulpgc.presence.domain.model.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class RegisterClockEventService implements RegisterClockEventUseCase {

    private static final long DUPLICATE_WINDOW_SECONDS = 120;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final EmployeeRepository employeeRepository;
    private final ScheduleAssignmentRepository assignmentRepository;
    private final ShiftExceptionRepository shiftExceptionRepository;
    private final ClockEventRepository clockEventRepository;
    private final ClockEventPublisher eventPublisher;
    private final QueryAttendanceService queryAttendanceService;

    public RegisterClockEventService(
            EmployeeRepository employeeRepository,
            ScheduleAssignmentRepository assignmentRepository,
            ShiftExceptionRepository shiftExceptionRepository,
            ClockEventRepository clockEventRepository,
            ClockEventPublisher eventPublisher,
            QueryAttendanceService queryAttendanceService
    ) {
        this.employeeRepository = employeeRepository;
        this.assignmentRepository = assignmentRepository;
        this.shiftExceptionRepository = shiftExceptionRepository;
        this.clockEventRepository = clockEventRepository;
        this.eventPublisher = eventPublisher;
        this.queryAttendanceService = queryAttendanceService;
    }

    @Override
    public ClockEventRegistrationResult register(RegisterClockCommand command) {
        if (command == null) {
            throw new InvalidDataException("Faltan los datos para registrar el fichaje.");
        }
        if (command.employeeId() == null || command.employeeId().isBlank()) {
            throw new InvalidDataException("Debes seleccionar un empleado para poder fichar.");
        }
        if (command.type() == null) {
            throw new InvalidDataException("Debes indicar si el fichaje es de entrada o de salida.");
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

        // If this OUT closes an overnight IN from the previous day, evaluate the shift start day too
        LocalDate summaryDate = resolveSummaryDate(windowEvents, saved);
        LocalDateTime evalTime = eventTime.plusSeconds(1);
        DailyAttendanceSummary summary = queryAttendanceService.evaluateAndSyncIncidents(employee, summaryDate, evalTime);

        if (eventPublisher != null) {
            eventPublisher.publish(saved, employee, summary);
        }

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
                "La fecha " + eventDate + " está fuera del periodo de vigencia del horario asignado a este empleado.");
    }

    private void validateNoDuplicateOrIncoherence(
            List<ClockEvent> windowEvents,
            LocalDateTime eventTime,
            ClockEventType newType
    ) {
        String typeLabel = newType == ClockEventType.IN ? "entrada" : "salida";
        for (ClockEvent existing : windowEvents) {
            long secondsDiff = Math.abs(Duration.between(existing.timestamp(), eventTime).toSeconds());
            if (existing.type() == newType && secondsDiff <= DUPLICATE_WINDOW_SECONDS) {
                throw new DuplicateClockEventException(
                        "Ya existe un fichaje de " + typeLabel + " a las " + existing.timestamp().format(TIME_FMT)
                                + " (diferencia de " + secondsDiff + " segundos).");
            }
            if (secondsDiff == 0) {
                throw new DuplicateClockEventException(
                        "Ya existe un fichaje registrado exactamente a las " + eventTime.format(TIME_FMT) + ".");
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
                        "No se puede registrar una salida sin tener una entrada abierta previamente.");
            }
            long hoursSinceIn = Duration.between(lastPrior.timestamp(), eventTime).toHours();
            if (hoursSinceIn > 28) {
                throw new IncoherentClockEventException(
                        "La última entrada abierta del " + lastPrior.timestamp().format(DATE_TIME_FMT)
                                + " supera el límite máximo de 28 horas.");
            }
        } else {
            if (lastPrior != null && lastPrior.type() == ClockEventType.IN) {
                boolean sameDay = lastPrior.timestamp().toLocalDate().equals(eventTime.toLocalDate());
                long hoursSinceIn = Duration.between(lastPrior.timestamp(), eventTime).toHours();
                if (sameDay || hoursSinceIn < 20) {
                    throw new IncoherentClockEventException(
                            "Esta persona ya tiene una entrada abierta desde el "
                                    + lastPrior.timestamp().format(DATE_TIME_FMT) + " pendiente de salida.");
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
