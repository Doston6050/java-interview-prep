package uz.javaprep.dto;

import java.util.List;

public record QuizQuestionDto(int index, String question, String language, String code, List<String> options, int answer, String explanation) {
}
