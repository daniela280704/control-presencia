package software.ulpgc.presence.domain.model;

import java.time.LocalDateTime;

public record WorkInterval(
        LocalDateTime clockIn,
        LocalDateTime clockOut,
        long workedMinutes
) {
    public boolean isOpen() {
        return clockOut == null;
    }
}
