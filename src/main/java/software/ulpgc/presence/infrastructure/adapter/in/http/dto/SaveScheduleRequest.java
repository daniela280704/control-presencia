package software.ulpgc.presence.infrastructure.adapter.in.http.dto;

import java.util.List;

public record SaveScheduleRequest(
        String code,
        String name,
        String description,
        String type,
        String workCenter,
        List<String> workingDays,
        List<TimeSlotRequest> slots,
        Integer graceMinutes,
        String actor
) {
    public record TimeSlotRequest(
            String label,
            String startTime,
            String endTime,
            boolean crossesMidnight
    ) {
    }
}
