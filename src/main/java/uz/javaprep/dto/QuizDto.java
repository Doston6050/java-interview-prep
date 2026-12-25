package uz.javaprep.dto;

import java.util.List;

public record QuizDto(Long lessonId, int total, Integer bestScore, int attempts, List<QuizQuestionDto> items) {
}
