package uz.javaprep.service;

public record AnswerEvaluatedEvent(Long userId, Long questionId, Long attemptId, int score, boolean followUp) {
}
