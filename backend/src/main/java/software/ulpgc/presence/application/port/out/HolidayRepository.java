package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.Holiday;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HolidayRepository {
    Holiday save(Holiday holiday);

    Optional<Holiday> findForDateAndWorkCenter(LocalDate date, String workCenter);

    List<Holiday> findAll();

    boolean deleteById(String id);
}
