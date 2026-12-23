package uz.javaprep.dto;

import java.time.LocalDate;

public record DailyActivityDto(LocalDate date, long attempts, double averageScore) {
}
