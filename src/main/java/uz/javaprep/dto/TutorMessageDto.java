package uz.javaprep.dto;

import java.time.Instant;

public record TutorMessageDto(Long id, String role, String content, Long questionId, Instant createdAt) {
}
