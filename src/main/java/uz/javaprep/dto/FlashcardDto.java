package uz.javaprep.dto;

import java.time.Instant;

public record FlashcardDto(Long questionId, String question, String answer, Long lessonId, String lessonTitle, Long moduleId,
                           String moduleTitle, Integer intervalDays, Instant dueAt) {
}
