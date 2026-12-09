package software.ulpgc.presence.application.port.in;

import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.ClockEventType;
import software.ulpgc.presence.domain.model.ClockOrigin;
import software.ulpgc.presence.domain.model.DailyAttendanceSummary;

import java.time.LocalDateTime;

public interface RegisterClockEventUseCase {

    ClockEventRegistrationResult register(RegisterClockCommand command);

    record RegisterClockCommand(
            String employeeId,
            ClockEventType type,
            LocalDateTime timestamp,
            ClockOrigin origin,
            String notes
    ) {
    }

    record ClockEventRegistrationResult(
            ClockEvent event,
            DailyAttendanceSummary dailySummary
    ) {
    }
}
