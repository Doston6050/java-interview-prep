package uz.javaprep.dto;

import java.util.List;

public record LessonDetailDto(Long id, Integer orderNo, String title, Long moduleId, String moduleTitle,
                              Long prevLessonId, Long nextLessonId, List<QuestionDto> questions) {
}
