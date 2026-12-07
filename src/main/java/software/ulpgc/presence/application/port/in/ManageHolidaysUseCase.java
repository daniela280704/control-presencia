package software.ulpgc.presence.application.port.in;

import software.ulpgc.presence.domain.model.Holiday;

import java.time.LocalDate;
import java.util.List;

public interface ManageHolidaysUseCase {

    Holiday createHoliday(LocalDate date, String name, String workCenter, String actor);

    List<Holiday> listHolidays();

    void deleteHoliday(String holidayId, String actor);
}
