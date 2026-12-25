package uz.javaprep.dto;

import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public record PlanRequest(@NotNull(message = "Intervyu sanasini kiriting") LocalDate interviewDate,
                          @NotNull(message = "Kunlik vaqtni tanlang") Integer dailyMinutes,
                          List<DayOfWeek> skipDays) {
}
