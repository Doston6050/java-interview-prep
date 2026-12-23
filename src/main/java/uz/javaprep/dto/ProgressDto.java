package uz.javaprep.dto;

public record ProgressDto(Long id, Integer orderNo, String title, long totalQuestions, long answeredQuestions,
                          long masteredQuestions, double averageBestScore, int percent) {
}
