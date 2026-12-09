package software.ulpgc.presence.infrastructure.adapter.in.http.dto;

public record ShiftExceptionRequest(
        String employeeId,
        String date,
        String type,
        SaveScheduleRequest.TimeSlotRequest customSlot,
        String reason,
        String actor
) {
}
