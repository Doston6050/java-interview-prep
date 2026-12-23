package uz.javaprep.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SpeechSegmentsRequest(@NotBlank @Size(max = 60000) String text) {
}
