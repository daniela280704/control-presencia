package software.ulpgc.presence.infrastructure.adapter.out.persistence.file;

import software.ulpgc.presence.application.port.out.TrackingEventFileStore;
import software.ulpgc.presence.domain.model.ClockEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.format.DateTimeFormatter;

/**
 * Adaptador de salida complementario que persiste cada fichaje de forma append-only
 * en ficheros diarios (data/events/YYYY/YYYYMMDD.log) para auditoría inmutable.
 */
public class DailyLogFileEventStore implements TrackingEventFileStore {

    private static final DateTimeFormatter YEAR_FMT = DateTimeFormatter.ofPattern("yyyy");
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final Path rootDirectory;

    public DailyLogFileEventStore(Path rootDirectory) {
        this.rootDirectory = rootDirectory;
    }

    @Override
    public synchronized void append(ClockEvent event, String employeeCode) {
        try {
            String year = event.timestamp().format(YEAR_FMT);
            String day = event.timestamp().format(DAY_FMT);
            Path yearDir = rootDirectory.resolve(year);
            Files.createDirectories(yearDir);
            Path logFile = yearDir.resolve(day + ".log");

            String line = String.format(
                    "%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s%n",
                    event.recordedAt(),
                    event.id(),
                    employeeCode,
                    event.employeeId(),
                    event.timestamp(),
                    event.type(),
                    event.origin(),
                    event.workCenter()
            );
            Files.writeString(
                    logFile,
                    line,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException e) {
            throw new IllegalStateException("Error escribiendo traza diaria de fichajes.", e);
        }
    }
}
