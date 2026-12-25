package uz.javaprep.dto;

import java.time.Instant;

public record FlashcardRatingDto(Long questionId, int intervalDays, Instant dueAt) {
}
