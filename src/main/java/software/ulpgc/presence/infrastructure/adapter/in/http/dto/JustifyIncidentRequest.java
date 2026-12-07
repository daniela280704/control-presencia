package software.ulpgc.presence.infrastructure.adapter.in.http.dto;

public record JustifyIncidentRequest(
        String justification,
        String note,
        String actor
) {
}
