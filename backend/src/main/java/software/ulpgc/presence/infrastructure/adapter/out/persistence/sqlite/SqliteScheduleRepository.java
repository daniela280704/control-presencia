package software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite;

import software.ulpgc.presence.application.port.out.ScheduleRepository;
import software.ulpgc.presence.domain.model.Schedule;
import software.ulpgc.presence.domain.model.ScheduleType;
import software.ulpgc.presence.domain.model.TimeSlot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

public class SqliteScheduleRepository implements ScheduleRepository {

    private final SqliteConnectionProvider connectionProvider;

    public SqliteScheduleRepository(SqliteConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Schedule save(Schedule schedule) {
        String upsertSchedule = """
                INSERT INTO schedules (id, code, name, description, type, work_center, working_days, grace_minutes, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    code = excluded.code,
                    name = excluded.name,
                    description = excluded.description,
                    type = excluded.type,
                    work_center = excluded.work_center,
                    working_days = excluded.working_days,
                    grace_minutes = excluded.grace_minutes,
                    active = excluded.active
                """;
        String deleteSlots = "DELETE FROM schedule_slots WHERE schedule_id = ?";
        String insertSlot = """
                INSERT INTO schedule_slots (schedule_id, slot_order, label, start_time, end_time, crosses_midnight)
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = connectionProvider.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(upsertSchedule)) {
                    ps.setString(1, schedule.id());
                    ps.setString(2, schedule.code());
                    ps.setString(3, schedule.name());
                    ps.setString(4, schedule.description());
                    ps.setString(5, schedule.type().name());
                    ps.setString(6, schedule.workCenter());
                    ps.setString(7, serializeDays(schedule.workingDays()));
                    ps.setInt(8, schedule.graceMinutes());
                    ps.setInt(9, schedule.active() ? 1 : 0);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(deleteSlots)) {
                    ps.setString(1, schedule.id());
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(insertSlot)) {
                    for (int i = 0; i < schedule.slots().size(); i++) {
                        TimeSlot slot = schedule.slots().get(i);
                        ps.setString(1, schedule.id());
                        ps.setInt(2, i);
                        ps.setString(3, slot.label());
                        ps.setString(4, slot.startTime().toString());
                        ps.setString(5, slot.endTime().toString());
                        ps.setInt(6, slot.crossesMidnight() ? 1 : 0);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                conn.commit();
                return schedule;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error guardando horario en SQLite: " + schedule.id(), e);
        }
    }

    @Override
    public Optional<Schedule> findById(String id) {
        String sql = "SELECT * FROM schedules WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                List<TimeSlot> slots = loadSlots(conn, id);
                return Optional.of(map(rs, slots));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando horario por id: " + id, e);
        }
    }

    @Override
    public Optional<Schedule> findByCode(String code) {
        String sql = "SELECT * FROM schedules WHERE UPPER(code) = UPPER(?)";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                String id = rs.getString("id");
                List<TimeSlot> slots = loadSlots(conn, id);
                return Optional.of(map(rs, slots));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando horario por código: " + code, e);
        }
    }

    @Override
    public List<Schedule> findAll() {
        String sql = "SELECT * FROM schedules ORDER BY code ASC";
        List<Schedule> result = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String id = rs.getString("id");
                List<TimeSlot> slots = loadSlots(conn, id);
                result.add(map(rs, slots));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Error listando horarios.", e);
        }
    }

    @Override
    public boolean deleteById(String id) {
        String sql = "DELETE FROM schedules WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Error eliminando horario: " + id, e);
        }
    }

    private List<TimeSlot> loadSlots(Connection conn, String scheduleId) throws SQLException {
        String sql = "SELECT label, start_time, end_time, crosses_midnight FROM schedule_slots WHERE schedule_id = ? ORDER BY slot_order ASC";
        List<TimeSlot> slots = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    slots.add(new TimeSlot(
                            rs.getString("label"),
                            LocalTime.parse(rs.getString("start_time")),
                            LocalTime.parse(rs.getString("end_time")),
                            rs.getInt("crosses_midnight") == 1
                    ));
                }
            }
        }
        return slots;
    }

    private Schedule map(ResultSet rs, List<TimeSlot> slots) throws SQLException {
        return new Schedule(
                rs.getString("id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("description"),
                ScheduleType.valueOf(rs.getString("type")),
                rs.getString("work_center"),
                deserializeDays(rs.getString("working_days")),
                slots,
                rs.getInt("grace_minutes"),
                rs.getInt("active") == 1
        );
    }

    private String serializeDays(Set<DayOfWeek> days) {
        return days.stream()
                .sorted(Comparator.comparingInt(DayOfWeek::getValue))
                .map(Enum::name)
                .collect(Collectors.joining(","));
    }

    private Set<DayOfWeek> deserializeDays(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        Set<DayOfWeek> set = EnumSet.noneOf(DayOfWeek.class);
        for (String token : csv.split(",")) {
            if (!token.isBlank()) {
                set.add(DayOfWeek.valueOf(token.trim()));
            }
        }
        return set;
    }
}
