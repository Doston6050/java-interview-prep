package uz.javaprep.dto;

import java.util.List;

public record QuizResultDto(int score, int total, int bestScore, int attempts, List<QuizCheckDto> items) {
}
