package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.Schedule;

import java.util.List;
import java.util.Optional;

public interface ScheduleRepository {
    Schedule save(Schedule schedule);

    Optional<Schedule> findById(String id);

    Optional<Schedule> findByCode(String code);

    List<Schedule> findAll();

    boolean deleteById(String id);
}
