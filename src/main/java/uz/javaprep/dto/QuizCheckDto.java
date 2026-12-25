package uz.javaprep.dto;

public record QuizCheckDto(int index, int chosen, int correct, boolean ok, String explanation) {
}
