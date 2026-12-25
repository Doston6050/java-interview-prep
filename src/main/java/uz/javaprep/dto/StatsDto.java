package uz.javaprep.dto;

import java.util.List;

public record StatsDto(long totalAttempts, long attemptsToday, long answeredQuestions, long masteredQuestions,
                       long totalQuestions, double averageScore, int streakDays, long dueReviews,
                       List<DailyActivityDto> activity, long quizzesTaken, long quizzesPerfect) {
}
