package software.ulpgc.presence.domain.model;

public enum ScheduleType {
    CONTINUOUS("Continuous Schedule"),
    SPLIT("Split Schedule"),
    SHIFT_GUARD("Shifts & Guards");

    private final String displayName;

    ScheduleType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
