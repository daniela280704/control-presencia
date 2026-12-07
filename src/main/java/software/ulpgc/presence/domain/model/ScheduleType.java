package software.ulpgc.presence.domain.model;

public enum ScheduleType {
    CONTINUOUS("Horario corrido"),
    SPLIT("Horario partido"),
    SHIFT_GUARD("Turnos y guardias");

    private final String displayName;

    ScheduleType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
