package software.ulpgc.presence.infrastructure.adapter.in.http.dto;

public record CreateEmployeeRequest(
        String code,
        String fullName,
        String department,
        String workCenter,
        String role,
        String actor
) {
}
