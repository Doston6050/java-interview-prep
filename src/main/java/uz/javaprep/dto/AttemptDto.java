package uz.javaprep.dto;

import java.time.Instant;
import java.util.List;

public record AttemptDto(Long id, Long questionId, Long parentAttemptId, String askedQuestion, String answer, int score,
                         String verdict, List<String> correct, List<String> missing, List<String> wrong,
                         String fullAnswer, String code, String followUp, String provider, String model,
                         Instant createdAt) {
}
