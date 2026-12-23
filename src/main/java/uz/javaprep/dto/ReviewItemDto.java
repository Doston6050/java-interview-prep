package uz.javaprep.dto;

import java.time.Instant;

public record ReviewItemDto(Long questionId, String text, Long lessonId, String lessonTitle, Long moduleId, String moduleTitle,
                            int lastScore, int bestScore, int attempts, int intervalDays, Instant dueAt) {
}
