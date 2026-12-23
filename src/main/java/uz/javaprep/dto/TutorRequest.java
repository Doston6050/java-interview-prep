package uz.javaprep.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TutorRequest(@NotBlank @Size(max = 3000) String message, Long questionId) {
}
