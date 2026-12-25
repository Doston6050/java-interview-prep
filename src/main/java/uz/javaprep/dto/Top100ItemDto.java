package uz.javaprep.dto;

public record Top100ItemDto(int rank, String key, String topic, Long questionId, String text, Long lessonId, String lessonTitle,
                            Long moduleId, String moduleTitle, Integer bestScore, int attempts) {
}
