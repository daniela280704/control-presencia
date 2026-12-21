package software.ulpgc.presence.domain.model;

import software.ulpgc.presence.domain.exception.InvalidDataException;

public record Employee(
        String id,
        String code,
        String fullName,
        String department,
        String workCenter,
        String role,
        boolean active
) {
    public Employee {
        if (id == null || id.isBlank()) {
            throw new InvalidDataException("Employee ID is required.");
        }
        if (code == null || code.isBlank()) {
            throw new InvalidDataException("Employee code is required.");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new InvalidDataException("Employee full name is required.");
        }
        if (workCenter == null || workCenter.isBlank()) {
            throw new InvalidDataException("Employee work center is required.");
        }
        department = department == null ? "" : department.trim();
        role = role == null ? "" : role.trim();
    }
}
