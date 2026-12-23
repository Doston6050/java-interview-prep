package uz.javaprep.dto;

import java.time.Instant;
import java.util.List;

public record MockInterviewDto(Long id, Long moduleId, String moduleTitle, String status, int questionCount, Integer totalScore,
                               Instant startedAt, Instant finishedAt, List<MockQuestionDto> questions) {
}
