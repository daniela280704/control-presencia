package software.ulpgc.presence.domain.model;

import software.ulpgc.presence.domain.exception.InvalidDataException;

import java.time.LocalDate;

public record Holiday(
        String id,
        LocalDate date,
        String name,
        String workCenter
) {
    public static final String ALL_CENTERS = "ALL";

    public Holiday {
        if (id == null || id.isBlank()) {
            throw new InvalidDataException("El identificador del festivo es obligatorio.");
        }
        if (date == null) {
            throw new InvalidDataException("La fecha del festivo es obligatoria.");
        }
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("El nombre del festivo es obligatorio.");
        }
        workCenter = (workCenter == null || workCenter.isBlank()) ? ALL_CENTERS : workCenter.trim();
    }

    public boolean appliesTo(String center) {
        return ALL_CENTERS.equalsIgnoreCase(workCenter) || workCenter.equalsIgnoreCase(center);
    }
}
