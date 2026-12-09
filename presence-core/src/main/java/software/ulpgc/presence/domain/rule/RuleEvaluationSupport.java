package software.ulpgc.presence.domain.rule;

import software.ulpgc.presence.domain.model.*;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

final class RuleEvaluationSupport {

    static final long EARLY_DEPARTURE_TOLERANCE_MINUTES = 5;
    static final long MISSING_CLOCK_OUT_GRACE_MINUTES = 30;
    static final long OVERTIME_THRESHOLD_MINUTES = 30;

    private RuleEvaluationSupport() {
    }

    static List<WorkInterval> pairChronologicalEvents(List<ClockEvent> events) {
        List<ClockEvent> sorted = events.stream()
                .sorted(Comparator.comparing(ClockEvent::timestamp))
                .toList();

        List<WorkInterval> intervals = new ArrayList<>();
        ClockEvent openIn = null;
        for (ClockEvent event : sorted) {
            if (event.type() == ClockEventType.IN) {
                if (openIn != null) {
                    intervals.add(new WorkInterval(openIn.timestamp(), null, 0));
                }
                openIn = event;
            } else if (event.type() == ClockEventType.OUT && openIn != null) {
                long minutes = Math.max(0, Duration.between(openIn.timestamp(), event.timestamp()).toMinutes());
                intervals.add(new WorkInterval(openIn.timestamp(), event.timestamp(), minutes));
                openIn = null;
            }
        }
        if (openIn != null) {
            intervals.add(new WorkInterval(openIn.timestamp(), null, 0));
        }
        return intervals;
    }

    static Incident deterministicIncident(
            String employeeId,
            LocalDate date,
            IncidentType type,
            String suffixKey,
            String description,
            long deviationMinutes
    ) {
        String seed = employeeId + "|" + date + "|" + type.name() + "|" + suffixKey;
        String id = "INC-" + UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8))
                .toString()
                .substring(0, 8)
                .toUpperCase();
        return new Incident(
                id,
                employeeId,
                date,
                type,
                IncidentStatus.OPEN,
                description,
                deviationMinutes,
                "",
                "",
                null,
                Instant.now()
        );
    }

    static boolean isPastSlotStartPlusGrace(LocalDateTime now, LocalDateTime slotStart, int graceMinutes) {
        return !now.isBefore(slotStart.plusMinutes(graceMinutes));
    }

    static boolean isPastMissingOutThreshold(LocalDateTime now, LocalDateTime slotEnd) {
        return now.isAfter(slotEnd.plusMinutes(MISSING_CLOCK_OUT_GRACE_MINUTES));
    }
}
