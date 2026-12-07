package software.ulpgc.presence.infrastructure.adapter.in.http.dto;

public record CreateHolidayRequest(
        String date,
        String name,
        String workCenter,
        String actor
) {
}
