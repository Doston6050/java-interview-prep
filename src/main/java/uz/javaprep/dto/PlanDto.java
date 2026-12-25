package uz.javaprep.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public record PlanDto(boolean active, LocalDate interviewDate, Integer dailyMinutes, List<DayOfWeek> skipDays, LocalDate today,
                      String kind, long daysLeft, int studyDaysLeft, int totalLessons, int doneLessons, int lessonsPercent,
                      int timePercent, int perDay, int capacity, List<String> warnings, List<PlanTaskDto> tasks) {

    public static PlanDto inactive(LocalDate today) {
        return new PlanDto(false, null, null, List.of(), today, "NONE", 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of());
    }
}
