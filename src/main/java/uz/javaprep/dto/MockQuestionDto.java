package uz.javaprep.dto;

public record MockQuestionDto(int orderNo, Long questionId, String text, boolean answered, Integer score, Long attemptId) {
}
