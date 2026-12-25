package uz.javaprep.dto;

import jakarta.validation.constraints.NotNull;

public record FlashcardRateRequest(@NotNull FlashcardRating rating) {
}
