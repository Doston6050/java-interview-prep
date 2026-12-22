package uz.javaprep.dto;

public record QuestionDetailDto(Long id, Integer orderNo, String text, Long lessonId, String lessonTitle,
                                Long moduleId, String moduleTitle) {
}
