package uz.javaprep.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record QuizSubmitRequest(@NotNull @Size(min = 1, max = 10) List<@NotNull Integer> answers) {
}
