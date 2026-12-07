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
            throw new InvalidDataException("El identificador del empleado es obligatorio.");
        }
        if (code == null || code.isBlank()) {
            throw new InvalidDataException("El código del empleado es obligatorio.");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new InvalidDataException("El nombre completo del empleado es obligatorio.");
        }
        if (workCenter == null || workCenter.isBlank()) {
            throw new InvalidDataException("El centro de trabajo del empleado es obligatorio.");
        }
        department = department == null ? "" : department.trim();
        role = role == null ? "" : role.trim();
    }
}
